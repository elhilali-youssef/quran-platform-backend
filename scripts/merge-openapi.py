#!/usr/bin/env python3
"""Merge per-service springdoc contracts into docs/openapi.yaml.

Each microservice integration suite writes its own OpenAPI slice to
`<service>/target/openapi.yaml` from `/v3/api-docs.yaml`. This script merges
those slices into the published combined contract at `docs/openapi.yaml`
(and can verify that the published file is in sync with `--check`).

Usage:
    mvn test
    python3 scripts/merge-openapi.py
    python3 scripts/merge-openapi.py --check

Requires PyYAML.
"""
from __future__ import annotations

import argparse
from pathlib import Path
import sys

import yaml

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs" / "openapi.yaml"
SERVICES = [
    "access-service",
    "quran-service",
    "learning-service",
    "classroom-service",
    "notification-service",
    "reporting-service",
    "admin-service",
]


def merge() -> dict:
    openapi_version = None
    info = None
    security = None
    merged_paths: dict = {}
    merged_components: dict = {}
    owners: dict = {}

    for service in SERVICES:
        source = ROOT / service / "target" / "openapi.yaml"
        if not source.exists():
            raise SystemExit(f"Missing {source.relative_to(ROOT)}; run the service tests first.")
        spec = yaml.safe_load(source.read_text(encoding="utf-8"))
        if openapi_version is None:
            openapi_version = spec.get("openapi")
            info = spec.get("info")
            security = spec.get("security")
        else:
            if spec.get("openapi") != openapi_version:
                raise SystemExit(f"OpenAPI version mismatch in {service}.")
            if spec.get("info") != info:
                raise SystemExit(f"OpenAPI info mismatch in {service}.")

        for path, item in (spec.get("paths") or {}).items():
            if path in merged_paths:
                raise SystemExit(f"Duplicate OpenAPI path {path} in {owners[path]} and {service}.")
            merged_paths[path] = item
            owners[path] = service

        for section, entries in (spec.get("components") or {}).items():
            target = merged_components.setdefault(section, {})
            for name, value in (entries or {}).items():
                if name in target and target[name] != value:
                    raise SystemExit(
                        f"Conflicting component {section}/{name} between services (at {service})."
                    )
                target[name] = value

    def ordered(mapping: dict) -> dict:
        return {key: mapping[key] for key in sorted(mapping)}

    components = {
        section: ordered(merged_components[section]) for section in sorted(merged_components)
    }

    return {
        "openapi": openapi_version,
        "info": info,
        "servers": [
            {
                "url": "http://localhost:8080",
                "description": "Platform API gateway (local development)",
            }
        ],
        "security": security,
        "paths": ordered(merged_paths),
        "components": components,
    }


def render() -> str:
    return yaml.safe_dump(
        merge(), sort_keys=False, allow_unicode=True, default_flow_style=False, width=1000
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="verify docs/openapi.yaml is up to date")
    args = parser.parse_args()

    rendered = render()
    if args.check:
        current = DOCS.read_text(encoding="utf-8") if DOCS.exists() else ""
        if current != rendered:
            print("docs/openapi.yaml is out of date; run python3 scripts/merge-openapi.py", file=sys.stderr)
            return 1
        print("docs/openapi.yaml is up to date.")
        return 0

    DOCS.write_text(rendered, encoding="utf-8")
    spec = yaml.safe_load(rendered)
    print(
        f"Wrote {DOCS.relative_to(ROOT)} with {len(spec['paths'])} paths and "
        f"{len(spec['components'].get('schemas', {}))} schemas."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
