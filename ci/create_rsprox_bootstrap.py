#!/usr/bin/env python3

import argparse
import copy
import hashlib
import json
from pathlib import Path
from urllib.request import Request, urlopen


BASE_BOOTSTRAP_URL = (
    "https://raw.githubusercontent.com/runelite/static.runelite.net/"
    "dc197f1c305c712fcf496d8a2c3c0d02f3824d18/bootstrap.json"
)
EXPECTED_VERSION = "1.10.51"


def build_bootstrap(bootstrap, client_jar, client_url):
    if bootstrap.get("version") != EXPECTED_VERSION:
        raise ValueError(f"Expected RuneLite {EXPECTED_VERSION} bootstrap")
    if "static.runelite.net" in client_url or not client_url.startswith("https://"):
        raise ValueError("Client artifact URL must be a custom HTTPS URL")
    if not client_jar.is_file():
        raise FileNotFoundError(client_jar)

    result = copy.deepcopy(bootstrap)
    client_name = f"client-{EXPECTED_VERSION}.jar"
    artifacts = [
        artifact
        for artifact in result.get("artifacts", [])
        if artifact.get("name") == client_name
    ]
    if len(artifacts) != 1:
        raise ValueError(f"Expected exactly one {client_name} artifact")

    artifact = artifacts[0]
    artifact["path"] = client_url
    artifact["hash"] = hashlib.sha256(client_jar.read_bytes()).hexdigest()
    artifact["size"] = client_jar.stat().st_size
    artifact.pop("diffs", None)
    return result


def fetch_bootstrap(url):
    request = Request(url, headers={"User-Agent": "BastionHub-RuneLite-Bootstrap/1.0"})
    with urlopen(request, timeout=30) as response:
        return json.load(response)


def write_bootstrap(bootstrap, output_dir):
    output_dir.mkdir(parents=True, exist_ok=True)
    data = (json.dumps(bootstrap, indent=2, ensure_ascii=False) + "\n").encode("utf-8")
    bootstrap_path = output_dir / "bootstrap.json"
    bootstrap_path.write_bytes(data)
    signature_path = output_dir / "bootstrap.json.sha256"
    signature_path.write_text(hashlib.sha256(data).hexdigest() + "\n", encoding="ascii")


def main():
    parser = argparse.ArgumentParser(description="Create an RSProx-compatible RuneLite bootstrap")
    parser.add_argument("--client-jar", required=True, type=Path)
    parser.add_argument("--repository", required=True, help="GitHub repository in owner/name form")
    parser.add_argument("--release-tag", required=True)
    parser.add_argument("--output-dir", required=True, type=Path)
    args = parser.parse_args()

    if "/" not in args.repository or args.repository.startswith("/") or args.repository.endswith("/"):
        parser.error("--repository must use owner/name form")

    client_url = (
        f"https://github.com/{args.repository}/releases/download/"
        f"{args.release_tag}/{args.client_jar.name}"
    )
    bootstrap = build_bootstrap(fetch_bootstrap(BASE_BOOTSTRAP_URL), args.client_jar, client_url)
    write_bootstrap(bootstrap, args.output_dir)


if __name__ == "__main__":
    main()