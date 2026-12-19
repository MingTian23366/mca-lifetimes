"""Builds the compile classpath for MCA Lifetimes.

Environment variables:
  MC_DIR          Minecraft game directory containing libraries/ (required)
  VERSION_NAME    Version folder under versions/ (default: Fabulously Optimized)
  VERSION_DIR     Full version folder, overrides VERSION_NAME
  MCA_JAR         Path to mca-fabric-8.2.2+26.2.jar (required)
  EXTRA_LIBS      os.pathsep-separated jars or class directories; Fabric Loader,
                  Sponge Mixin, Fabric API modules and local stubs can go here
  MODS_DIR        Folder containing modmenu-*.jar (default: VERSION_DIR/mods)

Writes a ';' separated classpath to build/build-cp.txt.
"""

import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "build", "build-cp.txt")

MC_DIR = os.environ.get("MC_DIR")
VERSION_NAME = os.environ.get("VERSION_NAME", "Fabulously Optimized")
VERSION_DIR = os.environ.get("VERSION_DIR") or (
    os.path.join(MC_DIR, "versions", VERSION_NAME) if MC_DIR else ""
)
MCA_JAR = os.environ.get("MCA_JAR")
MODS_DIR = os.environ.get("MODS_DIR") or (
    os.path.join(VERSION_DIR, "mods") if VERSION_DIR else ""
)
EXTRA = [
    item for item in os.environ.get("EXTRA_LIBS", "").split(os.pathsep) if item
]


def maven_path(name):
    """group:artifact:version[:classifier] -> relative jar path."""
    parts = name.split(":")
    if len(parts) < 3:
        return None
    group, artifact, version = parts[0], parts[1], parts[2]
    classifier = parts[3] if len(parts) > 3 else None
    if classifier:
        version += "-" + classifier
    return os.path.join(*group.split("."), artifact, version, artifact + "-" + version + ".jar")


def main():
    missing_env = [
        key for key, value in (("MC_DIR", MC_DIR), ("MCA_JAR", MCA_JAR)) if not value
    ]
    if missing_env:
        print("missing environment variable(s):", ", ".join(missing_env))
        return 2

    version_json = os.path.join(VERSION_DIR, VERSION_NAME + ".json")
    mc_jar = os.path.join(VERSION_DIR, VERSION_NAME + ".jar")
    libraries = os.path.join(MC_DIR, "libraries")
    required = [p for p in (version_json, mc_jar, MCA_JAR) if not os.path.isfile(p)]
    if required:
        for path in required:
            print("missing required file:", path)
        return 2

    with open(version_json, "r", encoding="utf-8") as fh:
        data = json.load(fh)

    entries = [mc_jar, MCA_JAR]
    for lib in data.get("libraries", []):
        path = None
        downloads = lib.get("downloads") or {}
        artifact = downloads.get("artifact") or {}
        if artifact.get("path"):
            path = os.path.join(libraries, *artifact["path"].split("/"))
        elif lib.get("name"):
            rel = maven_path(lib["name"])
            if rel:
                path = os.path.join(libraries, rel)
        if path and path.endswith(".jar"):
            entries.append(path)

    entries.extend(EXTRA)
    if MODS_DIR:
        entries.extend(sorted(glob.glob(os.path.join(MODS_DIR, "modmenu-*.jar"))))

    seen = []
    for entry in entries:
        if entry not in seen:
            seen.append(entry)

    missing = [entry for entry in seen if not os.path.exists(entry)]
    usable = [entry for entry in seen if os.path.exists(entry)]
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as fh:
        fh.write(os.pathsep.join(usable))

    print("classpath entries:", len(usable))
    for entry in missing:
        print("  warning: skipped missing optional entry:", entry)
    return 0


if __name__ == "__main__":
    sys.exit(main())