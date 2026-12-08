"""Build the Java and Bedrock packs from the same source texture."""
import hashlib
import json
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parent.parent
DIST = ROOT / "dist"
ASSET = "duilisauce:duili_sauce"
PACK_NAME = "Duili Sauce 0.1.0"
JAVA_PACK = "DuiliSauce-0.1.0-java.zip"


def json_bytes(data):
    return (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode("utf-8")


def pack(name, entries):
    with ZipFile(DIST / name, "w") as archive:
        for path, content in sorted(entries.items()):
            archive.writestr(ZipInfo(path), content, compress_type=ZIP_DEFLATED)


def main():
    texture = (ROOT / "packs/duili_sauce.png").read_bytes()
    if (texture[:8] != b"\x89PNG\r\n\x1a\n"
            or texture[16:24] not in {bytes.fromhex("0000001000000010"), bytes.fromhex("0000002000000020")}
            or texture[25] != 6):
        raise ValueError("Use a transparent RGBA PNG at 16×16 or 32×32.")
    DIST.mkdir(exist_ok=True)
    pack(JAVA_PACK, {
        "pack.mcmeta": json_bytes({"pack": {
            "description": "对立酱",
            "min_format": [88, 0],
            "max_format": [97, 1],
        }}),
        "assets/duilisauce/items/duili_sauce.json": json_bytes({"model": {
            "type": "minecraft:model", "model": "duilisauce:item/duili_sauce",
        }}),
        "assets/duilisauce/models/item/duili_sauce.json": json_bytes({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "duilisauce:item/duili_sauce"},
        }),
        "assets/duilisauce/textures/item/duili_sauce.png": texture,
        "pack.png": texture,
    })
    pack("duili-sauce.mcpack", {
        "manifest.json": json_bytes({
            "format_version": 2,
            "header": {
                "description": "对立酱的基岩版物品贴图",
                "name": PACK_NAME,
                "uuid": "17a5781f-1bb5-44f8-96dc-163563101bd4",
                "version": [0, 1, 0],
                "min_engine_version": [1, 21, 0],
            },
            "modules": [{
                "description": "对立酱",
                "type": "resources",
                "uuid": "07125bec-b1f9-478a-af07-d866af26ac69",
                "version": [0, 1, 0],
            }],
        }),
        "textures/item_texture.json": json_bytes({
            "resource_pack_name": PACK_NAME,
            "texture_name": "atlas.items",
            "texture_data": {ASSET: {"textures": "textures/items/duili_sauce"}},
        }),
        "textures/items/duili_sauce.png": texture,
        "pack_icon.png": texture,
    })
    (DIST / "duili-sauce.json").write_bytes(json_bytes({
        "format_version": 2,
        "items": {"minecraft:mushroom_stew": [{
            "type": "definition",
            "model": ASSET,
            "bedrock_identifier": ASSET,
            "display_name": "对立酱",
            "bedrock_options": {"icon": ASSET, "creative_category": "items"},
            "components": {
                "minecraft:food": {"nutrition": 12, "saturation": 14.4},
            },
        }]},
    }))
    (DIST / "resource-pack.sha1").write_text(
        hashlib.sha1((DIST / JAVA_PACK).read_bytes(), usedforsecurity=False).hexdigest() + "\n",
        encoding="ascii",
    )


if __name__ == "__main__":
    main()
