#!/usr/bin/env python3
"""Fail-closed release gates. Publishing is only invoked by the tag workflow."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import urllib.request
import zipfile


def run(*args, **kwargs):
    return subprocess.run(args, check=True, text=True, capture_output=True, **kwargs).stdout.strip()


def validate(tag):
    versions = re.findall(r"^\s*version\s*=\s*(\S+)\s*$", Path("gradle.properties").read_text(), re.M)
    if len(versions) != 1 or not re.fullmatch(r"v(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)", tag):
        raise ValueError("Use a stable vX.Y.Z tag and exactly one version= in gradle.properties.")
    version = versions[0]
    if tag != f"v{version}":
        raise ValueError("Tag must match version in gradle.properties; update it before tagging.")
    head = run("git", "rev-parse", "HEAD")
    if run("git", "rev-parse", f"refs/tags/{tag}^{{commit}}") != head:
        raise ValueError("Checkout must be the tagged commit.")
    run("git", "merge-base", "--is-ancestor", head, "refs/remotes/origin/main")
    return version


def jars(version, directory=None):
    paths = [
        Path(directory or "client/build/libs") / f"AkhuPhone-mod-{version}.jar",
        Path(directory or "server/build/libs") / f"AkhuPhone-server-{version}.jar",
    ]
    for path, marker in zip(paths, ("fabric.mod.json", "plugin.yml")):
        if not path.is_file() or path.is_symlink():
            raise ValueError(f"Missing regular release jar: {path}; rebuild both projects.")
        with zipfile.ZipFile(path) as archive:
            if marker not in archive.namelist() or archive.testzip() is not None:
                raise ValueError(f"Invalid AkhuPhone jar: {path}")
    return paths


def api(endpoint, method="GET", payload=None):
    args = ["gh", "api", endpoint, "--method", method]
    kwargs = {}
    if payload is not None:
        args += ["--input", "-"]
        kwargs["input"] = json.dumps(payload)
    return json.loads(run(*args, **kwargs))


def upload(endpoint, path):
    # uploads.github.com is not gh's normal REST hostname. Use its exact endpoint.
    request = urllib.request.Request(
        f"https://uploads.github.com/{endpoint}/assets?name={path.name}",
        data=path.read_bytes(), method="POST",
        headers={"Authorization": f"Bearer {os.environ['GH_TOKEN']}",
                 "Content-Type": "application/java-archive",
                 "Accept": "application/vnd.github+json",
                 "X-GitHub-Api-Version": "2022-11-28"},
    )
    with urllib.request.urlopen(request, timeout=120) as response:
        json.load(response)


def publish(tag, version, paths, repository):
    # Listing errors are fatal (not interpreted as "release absent"). Include drafts.
    pages = json.loads(run("gh", "api", f"repos/{repository}/releases", "--paginate", "--slurp"))
    if any(release["tag_name"] == tag for page in pages for release in page):
        raise ValueError("Release already exists (including drafts); refusing to modify it.")
    endpoint = f"repos/{repository}/releases"
    release = api(endpoint, "POST", {
        "tag_name": tag,
        "target_commitish": run("git", "rev-parse", "HEAD"),
        "name": f"AkhuPhone {version}",
        "body": f"AkhuPhone {version}: Fabric client mod and Paper server plugin.",
        "draft": True,
        "prerelease": False,
    })
    # Use the returned immutable release ID, never upload by a tag lookup or --clobber.
    release_path = f"{endpoint}/{release['id']}"
    for path in paths:
        upload(release_path, path)
    attached = api(f"{release_path}/assets")
    expected = {path.name: path.stat().st_size for path in paths}
    actual = {asset["name"]: asset["size"] for asset in attached if asset["state"] == "uploaded"}
    if len(attached) != 2 or actual != expected:
        raise ValueError("Draft assets are incomplete; leaving draft unpublished for inspection.")
    # This is the ONLY visibility/latest transition, after both uploads are verified.
    api(release_path, "PATCH", {"draft": False, "prerelease": False, "make_latest": "true"})
    print(f"Published {tag} as latest with exactly both AkhuPhone jars.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("validate", "stage", "publish"))
    parser.add_argument("--tag", required=True)
    parser.add_argument("--directory", default="release-assets")
    args = parser.parse_args()
    version = validate(args.tag)
    if args.command == "validate":
        print(f"Release gates passed: {args.tag} matches version and is on main.")
    elif args.command == "stage":
        import shutil
        paths = jars(version)
        directory = Path(args.directory)
        directory.mkdir()  # Refuse stale output from a previous run.
        for path in paths:
            shutil.copyfile(path, directory / path.name)
        print(f"Staged exactly two AkhuPhone jars for {version}.")
    else:
        repository = os.environ["GITHUB_REPOSITORY"]
        paths = jars(version, args.directory)
        if {path.name for path in Path(args.directory).iterdir()} != {p.name for p in paths}:
            raise ValueError("Unexpected release asset; only the two AkhuPhone jars are allowed.")
        publish(args.tag, version, paths, repository)


if __name__ == "__main__":
    main()
