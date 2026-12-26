#!/usr/bin/env bash
set -euo pipefail

OUT="/home/antigravity/projeto-zepasa/raw_models"
mkdir -p "$OUT"

download_gh() {
    local repo="$1"
    local path="$2"
    local name="$3"
    echo "[DL] $name <- $repo/$path"
    gh api -H "Accept: application/vnd.github.raw" "repos/$repo/contents/$path" > "$OUT/$name.glb"
    ls -lh "$OUT/$name.glb"
}

Q="trebeljahr/quaternius-showcase"
S="kayquer/scitizia-frota-64"

# Characters & Enemies
download_gh "$Q" "public/glb/modular_men/Swat.glb"              "police"
download_gh "$Q" "public/glb/modular_men/Punk.glb"              "teammate"
download_gh "$Q" "public/glb/easy_enemies_pack/Snake_angry.glb" "snake"
download_gh "$Q" "public/glb/dinosaurs_pack/Velociraptor.glb"   "creature"
download_gh "$Q" "public/glb/dinosaurs_pack/Trex.glb"           "creature_boss"

# Loot & Equipment
download_gh "$Q" "public/glb/survival_pack/Battery_Big.glb"       "loot_sucata"
download_gh "$Q" "public/glb/cyberpunk_pack/Collectible_Gear.glb" "loot_industrial"
download_gh "$Q" "public/glb/survival_pack/Compass_Open.glb"      "loot_watch"
download_gh "$Q" "public/glb/cyberpunk_pack/Computer.glb"         "loot_computer"
download_gh "$Q" "public/glb/modular_sci_fi/Props_Capsule.glb"    "loot_core"
download_gh "$Q" "public/glb/modular_dungeon_1/Skull.glb"         "loot_fossil"
download_gh "$Q" "public/glb/survival_pack/Torch.glb"             "eq_flashlight"
download_gh "$Q" "public/glb/survival_pack/Radio.glb"             "eq_geiger"
download_gh "$Q" "public/glb/cyberpunk_pack/Pickup_Tank.glb"      "eq_filter"

# Interactive World Props & Vehicles
download_gh "$Q" "public/glb/modular_sci_fi/Props_Pod.glb"        "vacuum_pod"
download_gh "$Q" "public/glb/cyberpunk_pack/Computer_Large.glb"   "terminal_large"
download_gh "$Q" "public/glb/cyberpunk_pack/Tank.glb"             "n2_tank"
download_gh "$Q" "public/glb/modular_dungeon_1/Barrel.glb"        "barrel"
download_gh "$Q" "public/glb/nature_pack/Bush_1.glb"              "bush"
download_gh "$S" "models/rally_van_borralho.glb"                  "van"
download_gh "$S" "models/rally_sedan_granito.glb"                 "car"

echo "=== ALL 21 CC0 3D GLB MODELS DOWNLOADED ==="
