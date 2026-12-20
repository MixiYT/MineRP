import {readFileSync, readdirSync} from "node:fs";
import assert from "node:assert/strict";

const root = new URL("../main/resources/", import.meta.url);
const read = path => readFileSync(new URL(path, root));
const json = path => JSON.parse(read(path).toString());
const assets = "assets/minerp/";
const recipes = "data/minerp/recipe/";
const languages = ["ru_ru", "en_us"].map(lang => json(assets + "lang/" + lang + ".json"));

function png(path, width, height) {
    const data = read(assets + "textures/" + path + ".png");
    assert.equal(data.readUInt32BE(16), width, path);
    assert.equal(data.readUInt32BE(20), height, path);
}

const shaped = readdirSync(new URL(recipes, root)).filter(name => name.endsWith(".json"))
    .map(name => json(recipes + name)).filter(recipe => recipe.type === "minecraft:crafting_shaped");
function matches(recipe, grid) {
    const rows = recipe.pattern.map(line => [...line].map(c => c === " " ? null : recipe.key[c].item));
    return [rows, rows.map(row => [...row].reverse())].some(candidate => JSON.stringify(candidate) === JSON.stringify(grid));
}

function checkPiece(set, part, grid) {
    const id = set + "_" + part;
    const results = shaped.filter(recipe => matches(recipe, grid)).map(recipe => recipe.result.id);
    assert.deepEqual(results, ["minerp:" + id], id);
    for (const lang of languages) assert.ok(lang["item.minerp." + id], id);
    const model = json(assets + "models/item/" + id + ".json");
    assert.equal(model.textures.layer0, "minerp:item/" + id);
    png("item/" + id, 16, 16);
}

for (const [set, fabric] of [["varsity", "red"], ["utility", "green"], ["track", "blue"]]) {
    for (const layer of [1, 2]) png("models/armor/" + set + "_layer_" + layer, 64, 32);
    const a = "minerp:" + fabric + "_fabric";
    const b = "minerp:black_fabric";
    const c = "minerp:cloth";
    const t = "minerp:tyre";
    for (const [part, grid] of Object.entries({
        chestplate: [[a,null,a],[a,c,a],[c,a,c]],
        leggings: [[a,a,a],[b,null,b],[a,null,a]],
        boots: [[a,null,a],[t,null,t]]
    })) {
        checkPiece(set, part, grid);
    }
}
for (const [set, color] of [
    ["hoodie", "black"], ["flannel", "red"], ["denim", "blue"],
    ["rainwear", "yellow"], ["tailored", "brown"], ["puffer", "gray"]
]) {
    const a = "minerp:" + color + "_fabric";
    const b = "minerp:dense_fabric";
    const d = "minerp:cloth";
    const t = "minerp:tyre";
    for (const layer of [1, 2]) png("models/armor/" + set + "_layer_" + layer, 64, 32);
    for (const [part, grid] of Object.entries({
        helmet: [[a,a,a],[b,null,b]],
        chestplate: [[a,null,a],[b,a,b],[a,d,a]],
        leggings: [[a,b,a],[a,null,a],[d,null,d]],
        boots: [[a,null,a],[b,null,b],[t,null,t]]
    })) {
        const id = set + "_" + part;
        const results = shaped.filter(recipe => matches(recipe, grid)).map(recipe => recipe.result.id);
        assert.deepEqual(results, ["minerp:" + id], id);
        for (const lang of languages) assert.ok(lang["item.minerp." + id], id);
        assert.equal(json(assets + "models/item/" + id + ".json").textures.layer0, "minerp:item/" + id);
        png("item/" + id, 16, 16);
    }
}
for (const lang of languages) {
    assert.ok(lang["gui.minerp.bankomats.card_required"]);
    assert.ok(lang["gui.minerp.soda.toggle"]);
}
const parts = ["helmet", "chestplate", "leggings", "boots"];
const dyeable = json("data/minecraft/tags/item/dyeable.json");
assert.equal(dyeable.replace, false);
assert.deepEqual(dyeable.values.slice().sort(), ["puffer","basic","fleece"].flatMap(s => parts.map(p => "minerp:" + s + "_" + p)).sort());
for (const set of ["puffer","basic","fleece"]) {
    for (const layer of [1,2]) {
        png("models/armor/" + set + "_layer_" + layer, 64, 32);
        png("models/armor/" + set + "_layer_" + layer + "_overlay", 64, 32);
    }
    for (const part of parts) {
        const name = set + "_" + part;
        assert.equal(json(assets + "models/item/" + name + ".json").textures.layer1, "minerp:item/" + name + "_overlay");
        png("item/" + name + "_overlay",16,16);
    }
}
const cloth = "minerp:cloth", dense = "minerp:dense_fabric", thread = "minecraft:string", tyre = "minerp:tyre";
for (const [set, grids] of Object.entries({
    basic: [
        [[cloth,cloth,cloth],[thread,null,thread]],
        [[cloth,null,cloth],[cloth,cloth,cloth],[null,thread,null]],
        [[cloth,cloth,cloth],[cloth,null,cloth],[thread,null,thread]],
        [[thread,null,thread],[cloth,null,cloth],[tyre,null,tyre]]
    ],
    fleece: [
        [[dense,dense,dense],[dense,null,dense],[null,thread,null]],
        [[dense,null,dense],[dense,thread,dense],[cloth,dense,cloth]],
        [[dense,dense,dense],[cloth,null,cloth],[thread,null,thread]],
        [[dense,null,dense],[cloth,null,cloth],[tyre,null,tyre]]
    ]
})) parts.forEach((part, i) => checkPiece(set, part, grids[i]));

for (const [set, main, accent] of [
    ["army","green","brown"], ["officer","green","yellow"], ["fsb","black","blue"],
    ["swat","black","gray"], ["guard","blue","black"], ["rescue","red","yellow"], ["recon","green","gray"], ["desert","yellow","brown"], ["commander","brown","gray"], ["assault","gray","black"], ["naval","blue","gray"], ["winter_ops","gray","blue"]
]) {
    const a = "minerp:" + main + "_fabric", b = "minerp:" + accent + "_fabric";
    checkPiece(set, "helmet", [[a,a,a],[b,dense,b]]);
    checkPiece(set, "chestplate", [[a,null,a],[b,dense,b],[a,a,a]]);
    checkPiece(set, "leggings", [[a,b,a],[dense,null,dense],[a,null,a]]);
    checkPiece(set, "boots", [[a,null,a],[dense,null,dense],[b,null,b]]);
    const scale = ["army","officer","desert","commander"].includes(set) ? 1 : 2;
    png("models/armor/" + set + "_layer_1",64 * scale,32 * scale);
    png("models/armor/" + set + "_layer_2",64,32);
}
const yellow = "minerp:yellow_fabric", leather = "minecraft:leather";
assert.deepEqual(shaped.filter(r => matches(r, [[leather,yellow,leather],[yellow,"minecraft:chest",yellow],[dense,yellow,dense]])).map(r => r.result.id),["minerp:courier_bag"]);
assert.ok(json("data/curios/tags/item/back.json").values.includes("minerp:courier_bag"));
png("item/courier_bag",64,64);
console.log("89 clothing recipes, textures, models, languages, dye tags and courier bag passed");
