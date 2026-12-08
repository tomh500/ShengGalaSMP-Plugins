"""Select vanilla recipes shared by two Spigot releases without new item tags."""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile

RECIPE_ROOT = "data/minecraft/recipe/"
TAG_ROOT = "data/minecraft/tags/item/"


def references(node):
    if isinstance(node, str) and node.startswith("#"):
        name = node.removeprefix("#")
        yield name if ":" in name else f"minecraft:{name}"
    elif isinstance(node, list):
        for value in node:
            yield from references(value)
    elif isinstance(node, dict):
        for value in node.values():
            yield from references(value)


def generate(old_server, new_server):
    with ZipFile(old_server) as old, ZipFile(new_server) as new:
        old_names, new_names = set(old.namelist()), set(new.namelist())
        added_tags = {
            "minecraft:" + name.removeprefix(TAG_ROOT).removesuffix(".json")
            for name in new_names - old_names
            if name.startswith(TAG_ROOT) and name.endswith(".json")
        }
        for name in sorted(old_names & new_names):
            if name.startswith(RECIPE_ROOT) and name.endswith(".json"):
                if added_tags.isdisjoint(references(json.loads(new.read(name)))):
                    yield "minecraft:" + name.removeprefix(RECIPE_ROOT).removesuffix(".json")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("spigot_26_2", type=Path)
    parser.add_argument("spigot_26_3", type=Path)
    parser.add_argument("allowlist", type=Path)
    args = parser.parse_args()
    args.allowlist.write_text("\n".join(generate(args.spigot_26_2, args.spigot_26_3)) + "\n", encoding="ascii")
