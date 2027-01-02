"""Inspect or publish Nine Lives to Modrinth API v2 using a local PAT token.

Never prints or logs the token. Reads from MODRINTH_TOKEN or ~/.config/modrinth/token.
"""
from __future__ import annotations

import argparse
import json
import mimetypes
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid
from pathlib import Path

API = "https://api.modrinth.com/v2"
USER_AGENT = "reystin/nine-lives (https://github.com/reystin/nine-lives)"
GITHUB_REPO = "https://github.com/reystin/nine-lives"

REPO_ROOT = Path(__file__).resolve().parent.parent


def load_token() -> str:
    token = os.environ.get("MODRINTH_TOKEN", "").strip()
    if not token:
        token_path = Path.home() / ".config" / "modrinth" / "token"
        if token_path.exists():
            token = token_path.read_text(encoding="utf-8").strip()
    if not token:
        raise SystemExit(
            "Modrinth PAT not found. Create one at https://modrinth.com/settings/pats "
            "and save it to ~/.config/modrinth/token (or set MODRINTH_TOKEN)."
        )
    return token


def read_mod_version() -> tuple[str, str]:
    props = (REPO_ROOT / "gradle.properties").read_text(encoding="utf-8")
    m_ver = re.search(r"^mod_version=(.+)$", props, re.M)
    m_mc = re.search(r"^minecraft_version=(.+)$", props, re.M)
    if not m_ver or not m_mc:
        raise SystemExit("Could not parse mod_version / minecraft_version from gradle.properties")
    return m_ver.group(1).strip(), m_mc.group(1).strip()


def api_json(
    method: str,
    path: str,
    token: str,
    payload: dict | None = None,
) -> tuple[int, dict | list | str | None]:
    url = f"{API}{path}"
    data = json.dumps(payload, ensure_ascii=False).encode("utf-8") if payload is not None else None
    headers = {
        "Authorization": token,
        "User-Agent": USER_AGENT,
    }
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            return resp.status, json.loads(raw) if raw.strip() else None
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        try:
            body = json.loads(raw)
        except Exception:
            body = raw
        return e.code, body


def api_multipart(
    method: str,
    path: str,
    token: str,
    json_field: tuple[str, dict],
    files: list[tuple[str, Path, str]],
) -> tuple[int, dict | list | str | None]:
    boundary = f"----NineLivesModrinth{uuid.uuid4().hex}"
    parts: list[bytes] = []

    field_name, payload = json_field
    parts.append(
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="{field_name}"\r\n'
        f"Content-Type: application/json\r\n\r\n".encode("utf-8")
        + json.dumps(payload, ensure_ascii=False).encode("utf-8")
        + b"\r\n"
    )

    for part_name, file_path, content_type in files:
        file_bytes = file_path.read_bytes()
        parts.append(
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="{part_name}"; filename="{file_path.name}"\r\n'
            f"Content-Type: {content_type}\r\n\r\n".encode("utf-8")
            + file_bytes
            + b"\r\n"
        )

    parts.append(f"--{boundary}--\r\n".encode("utf-8"))
    body = b"".join(parts)

    req = urllib.request.Request(
        f"{API}{path}",
        data=body,
        headers={
            "Authorization": token,
            "User-Agent": USER_AGENT,
            "Content-Type": f"multipart/form-data; boundary={boundary}",
            "Content-Length": str(len(body)),
        },
        method=method,
    )
    try:
        with urllib.request.urlopen(req, timeout=180) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            return resp.status, json.loads(raw) if raw.strip() else None
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        try:
            err_body = json.loads(raw)
        except Exception:
            err_body = raw
        return e.code, err_body


def api_upload_binary(
    method: str,
    path: str,
    token: str,
    file_path: Path,
    content_type: str,
) -> tuple[int, dict | str | None]:
    raw_bytes = file_path.read_bytes()
    req = urllib.request.Request(
        f"{API}{path}",
        data=raw_bytes,
        headers={
            "Authorization": token,
            "User-Agent": USER_AGENT,
            "Content-Type": content_type,
            "Content-Length": str(len(raw_bytes)),
        },
        method=method,
    )
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            return resp.status, json.loads(raw) if raw.strip() else None
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        try:
            err_body = json.loads(raw)
        except Exception:
            err_body = raw
        return e.code, err_body


def extract_latest_changelog(version: str) -> str:
    text = (REPO_ROOT / "publish" / "modrinth" / "changelog.md").read_text(encoding="utf-8")
    sections = re.split(r"(?m)^(?=## )", text.strip())
    for sec in sections:
        if sec.startswith(f"## {version}"):
            return sec.strip()
    return text.strip()


def find_project(token: str, project_id_or_slug: str | None) -> tuple[dict, list[dict]]:
    code, user = api_json("GET", "/user", token)
    if code != 200 or not isinstance(user, dict):
        raise SystemExit(f"Failed to authenticate with Modrinth (HTTP {code}): {user}")
    print(f"Authenticated as: {user.get('username')} (id={user.get('id')})")

    code, projects = api_json("GET", f"/user/{user['id']}/projects", token)
    if code != 200 or not isinstance(projects, list):
        raise SystemExit(f"Failed to list user projects (HTTP {code}): {projects}")

    if project_id_or_slug:
        for p in projects:
            if p.get("id") == project_id_or_slug or p.get("slug") == project_id_or_slug:
                return user, [p]
        code_p, proj = api_json("GET", f"/project/{project_id_or_slug}", token)
        if code_p == 200 and isinstance(proj, dict):
            return user, [proj]
        raise SystemExit(f"Project '{project_id_or_slug}' not found.")

    return user, projects


def inspect_cmd(token: str, project_arg: str | None) -> None:
    _, projects = find_project(token, project_arg)
    if not projects:
        print("No projects found on this Modrinth account.")
        return
    for p in projects:
        pid = p.get("id")
        slug = p.get("slug")
        print(
            f"- id={pid} slug={slug} title={p.get('title')!r} "
            f"status={p.get('status')} requested={p.get('requested_status')} "
            f"gallery={len(p.get('gallery') or [])}"
        )
        vc, vers = api_json("GET", f"/project/{pid}/version", token)
        if vc == 200 and isinstance(vers, list):
            for v in vers[:10]:
                print(
                    f"    version: {v.get('version_number')} ({v.get('name')}) "
                    f"status={v.get('status')} files={[f.get('filename') for f in v.get('files', [])]}"
                )


def publish_cmd(
    token: str,
    project_arg: str | None,
    upload_gallery: bool,
    submit_review: bool,
    archive_old: bool,
) -> None:
    mod_ver, mc_ver = read_mod_version()
    version_num = f"{mod_ver}+mc{mc_ver}"
    full_jar = REPO_ROOT / "build" / "libs" / f"ninelives-{version_num}.jar"
    server_jar = REPO_ROOT / "build" / "libs" / f"ninelives-server-{version_num}.jar"
    for p in (full_jar, server_jar):
        if not p.exists():
            raise SystemExit(f"Missing JAR: {p}. Run gradlew build first.")

    _, projects = find_project(token, project_arg)
    target = None
    if len(projects) == 1:
        target = projects[0]
    else:
        for p in projects:
            slug = (p.get("slug") or "").lower()
            title = (p.get("title") or "").lower()
            if "ninelives" in slug or "nine-lives" in slug or "nine lives" in title:
                target = p
                break
    if not target:
        raise SystemExit(
            f"Could not uniquely identify Nine Lives project among {[p.get('slug') for p in projects]}. "
            "Pass --project <id_or_slug>."
        )

    pid = target["id"]
    slug = target.get("slug") or pid
    print(f"Target project: id={pid} slug={slug} status={target.get('status')}")

    # 1. Update project body & metadata
    body_md = (
        (REPO_ROOT / "publish" / "modrinth" / "body.md")
        .read_text(encoding="utf-8")
        .replace("{{GITHUB}}", GITHUB_REPO)
    )
    patch_data = {
        "body": body_md,
        "description": "Half a heart, nine lives: earn lives with advancements, revive friends, and show off customizable 3D overhead badges.",
        "client_side": "optional",
        "server_side": "required",
        "source_url": GITHUB_REPO,
        "issues_url": f"{GITHUB_REPO}/issues",
    }
    code, resp = api_json("PATCH", f"/project/{pid}", token, patch_data)
    if code not in (200, 204):
        raise SystemExit(f"Failed to update project body (HTTP {code}): {resp}")
    print("Updated project description & body.")

    # 2. Check if version already exists before creating (and optionally archive older pre-consent versions)
    vc, existing_versions = api_json("GET", f"/project/{pid}/version", token)
    if vc == 200 and isinstance(existing_versions, list):
        if archive_old:
            for v in existing_versions:
                if v.get("version_number") != version_num and v.get("status") != "archived":
                    ac, aresp = api_json("PATCH", f"/version/{v['id']}", token, {"status": "archived"})
                    print(f"Archived old version {v.get('version_number')} (HTTP {ac})")
        for v in existing_versions:
            if v.get("version_number") == version_num:
                print(f"Version {version_num} already exists (id={v.get('id')}); skipping upload.")
                break
        else:
            changelog = extract_latest_changelog(mod_ver)
            version_payload = {
                "project_id": pid,
                "name": f"Nine Lives {mod_ver} for Minecraft {mc_ver}",
                "version_number": version_num,
                "changelog": changelog,
                "dependencies": [
                    {"project_id": "P7dR8mSH", "dependency_type": "required"},  # Fabric API
                    {"project_id": "mOgUt4GM", "dependency_type": "optional"},  # Mod Menu
                    {"project_id": "Q2OqKxDG", "dependency_type": "optional"},  # Better Advancements
                ],
                "game_versions": [mc_ver],
                "version_type": "release",
                "loaders": ["fabric"],
                "featured": True,
                "status": "listed",
                "file_parts": ["full", "server"],
                "primary_file": "full",
            }
            code, vresp = api_multipart(
                "POST",
                "/version",
                token,
                ("data", version_payload),
                [
                    ("full", full_jar, "application/java-archive"),
                    ("server", server_jar, "application/java-archive"),
                ],
            )
            if code != 200:
                raise SystemExit(f"Failed to upload version {version_num} (HTTP {code}): {vresp}")
            print(f"Uploaded version {version_num} (id={vresp.get('id') if isinstance(vresp, dict) else vresp}).")

    # 3. Optionally upload fresh 3D badge showcase gallery items
    if upload_gallery:
        existing_titles = {
            (img.get("title") or "").strip().lower() for img in (target.get("gallery") or [])
        }
        gallery_items = [
            (
                REPO_ROOT / "docs" / "images" / "badge3d_day_night_showcase.png",
                "All 8 3D Badges — Day & Night",
                "All 8 unlockable 3D voxel overhead badges compared in daylight and midnight.",
                False,
                10,
            ),
            (
                REPO_ROOT / "docs" / "images" / "en" / "ninelives_badge3d_crown_halo.png",
                "Master Crown (100%) + Halo Ring",
                "Upgraded Master Crown 3D badge with protruding gems, halo ring, and bloom.",
                False,
                11,
            ),
            (
                REPO_ROOT / "docs" / "images" / "en" / "ninelives_badge3d_dragon_shoulder.png",
                "Dragon Slayer on Shoulder",
                "Dragon Slayer 3D badge perched on the player's shoulder with sparkles.",
                False,
                12,
            ),
            (
                REPO_ROOT / "docs" / "images" / "en" / "ninelives_badge3d_heart_runes.png",
                "Heartkeeper + Orbiting Crystals",
                "Multi-layer winged 3D Heartkeeper badge with orbiting golden crystals.",
                False,
                13,
            ),
            (
                REPO_ROOT / "docs" / "images" / "en" / "ninelives_inventory_button.png",
                "Inventory Lives Pill & Live 3D Badge",
                "Docked lives counter pill and live 3D badge preview inside InventoryScreen.",
                False,
                14,
            ),
        ]
        for path, title, desc, featured, ordering in gallery_items:
            if title.lower() in existing_titles:
                print(f"Gallery item already exists: {title}")
                continue
            if not path.exists():
                print(f"Skipping missing gallery file: {path}")
                continue
            ext = path.suffix.lstrip(".").lower()
            ctype = mimetypes.guess_type(path.name)[0] or "image/png"
            qs = urllib.parse.urlencode(
                {
                    "ext": ext,
                    "featured": str(featured).lower(),
                    "title": title,
                    "description": desc,
                    "ordering": ordering,
                }
            )
            gc, gresp = api_upload_binary("POST", f"/project/{pid}/gallery?{qs}", token, path, ctype)
            if gc in (200, 204):
                print(f"Uploaded gallery image: {title}")
            else:
                print(f"Warning: gallery '{title}' returned HTTP {gc}: {gresp}")

    # 4. Optionally submit draft/rejected project for moderation review
    if submit_review and target.get("status") in ("draft", "rejected"):
        sc, sresp = api_json("PATCH", f"/project/{pid}", token, {"status": "processing", "requested_status": "approved"})
        if sc in (200, 204):
            print("Submitted project for Modrinth review (status -> processing).")
        else:
            sc2, sresp2 = api_json("PATCH", f"/project/{pid}", token, {"requested_status": "approved"})
            print(f"Re-submit check: status=processing -> HTTP {sc} ({sresp}); requested_status -> HTTP {sc2} ({sresp2})")

    print(f"Done: https://modrinth.com/mod/{slug}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Inspect or publish Nine Lives to Modrinth.")
    parser.add_argument("--inspect", action="store_true", help="List projects and versions without modifying anything.")
    parser.add_argument("--publish", action="store_true", help="Update project body and upload current version JARs.")
    parser.add_argument("--project", default=None, help="Target Modrinth project ID or slug.")
    parser.add_argument("--gallery", action="store_true", help="Also upload new 3D badge showcase gallery PNGs.")
    parser.add_argument("--archive-old", action="store_true", help="Archive older versions before/after uploading.")
    parser.add_argument("--submit", action="store_true", help="If project is draft or rejected, request review.")
    args = parser.parse_args()

    token = load_token()
    if args.publish:
        publish_cmd(
            token,
            args.project,
            upload_gallery=args.gallery,
            submit_review=args.submit,
            archive_old=args.archive_old,
        )
    else:
        inspect_cmd(token, args.project)


if __name__ == "__main__":
    main()
