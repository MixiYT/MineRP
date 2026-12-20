"""Run with python src/test/clothing/check_sets.py from the project root."""
import json
from pathlib import Path

root = Path("src/main/resources")
assets = root / "assets/minerp"
sets = """city_armor city_armor_2 gentleman_armor varsity utility track hoodie flannel
denim rainwear tailored basic fleece puffer guard rescue alpine marine aviator forest
mechanic barista skater hiker tech_pulse tech_bastion""".split()


def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


translations = [read(assets / f"lang/{lang}.json") for lang in ("ru_ru", "en_us")]
recipes = {}
outputs = set()
for file in (root / "data/minerp/recipe").glob("*.json"):
    recipe = read(file)
    result = recipe.get("result")
    if not isinstance(result, dict):
        continue
    item = result.get("id")
    outputs.add(item)
    if recipe.get("type") == "minecraft:crafting_shaped":
        grid = tuple(tuple(json.dumps(recipe["key"].get(cell), sort_keys=True)
                           for cell in row) for row in recipe["pattern"])
        mirrored = tuple(row[::-1] for row in grid)
        recipes.setdefault(min(grid, mirrored), set()).add(item)

for name in sets:
    for piece in ("helmet", "chestplate", "leggings", "boots"):
        item = f"{name}_{piece}"
        assert all(lang.get("item.minerp." + item) for lang in translations), item
        model = read(assets / f"models/item/{item}.json")
        texture = model["textures"]["layer0"].removeprefix("minerp:")
        assert (assets / f"textures/{texture}.png").exists(), texture
        assert "minerp:" + item in outputs, item
        for matches in recipes.values():
            if "minerp:" + item in matches:
                assert len(matches) == 1, matches
print(f"Verified {len(sets)} complete sets")
