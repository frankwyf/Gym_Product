#!/usr/bin/env python3
"""Query OSV for the resolved artifacts in Maven dependency:list output."""

import argparse
import json
from pathlib import Path
import urllib.request

SCOPES = {"compile", "runtime", "provided", "test", "system"}


def read_dependencies(path):
    dependencies = set()
    for line in path.read_text().splitlines():
        fields = line.strip().split()
        if not fields:
            continue
        coordinate = fields[0].split(":")
        if len(coordinate) not in (5, 6) or coordinate[-1] not in SCOPES:
            continue
        group, artifact = coordinate[:2]
        version, scope = coordinate[-2:]
        dependencies.add((f"{group}:{artifact}", version, scope))
    if not dependencies:
        raise ValueError(f"No resolved dependencies found in {path}")
    return sorted(dependencies)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    dependencies = read_dependencies(args.input)
    packages = sorted({(name, version) for name, version, _ in dependencies})
    findings = []
    for offset in range(0, len(packages), 100):
        batch = packages[offset:offset + 100]
        queries = [
            {"package": {"ecosystem": "Maven", "name": name}, "version": version}
            for name, version in batch
        ]
        request = urllib.request.Request(
            "https://api.osv.dev/v1/querybatch",
            data=json.dumps({"queries": queries}).encode(),
            headers={"Content-Type": "application/json"},
        )
        with urllib.request.urlopen(request, timeout=120) as response:
            results = json.load(response)["results"]
        if len(results) != len(batch):
            raise RuntimeError("OSV returned an incomplete batch")
        for (name, version), result in zip(batch, results):
            ids = [item["id"] for item in result.get("vulns", [])]
            if ids:
                findings.append({"package": name, "version": version, "advisories": ids})

    report = {"resolvedArtifacts": dependencies, "queriedPackages": len(packages), "findings": findings}
    args.output.write_text(json.dumps(report, indent=2) + "\n")
    print(f"Queried {len(packages)} packages, {len(findings)} with advisories")


if __name__ == "__main__":
    main()
