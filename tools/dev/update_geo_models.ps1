# Regenerate geological rock model JSONs using existing textures
$assetRoot = "D:\mod\1.20.1\forgeborneodyssey\src\main\resources\assets\forgeborneodyssey"
$modid = "forgeborneodyssey"
$blockModelDir = "$assetRoot\models\block"

# Canonical geology texture paths (Phase 1-2): textures/block/geology/<rock>.png
# Only non-vanilla rocks are registered as custom blocks; granite/diorite/basalt/
# andesite/tuff map to vanilla blocks and need no model assets.
$rocks = @(
    "boulder_conglomerate", "conglomerate", "sandstone", "siltstone", "shale", "mudstone",
    "claystone", "limestone", "dolomite", "chert", "chalk",
    "granodiorite", "gabbro", "peridotite", "rhyolite",
    "slate", "phyllite", "schist", "marble", "quartzite", "gneiss", "amphibolite", "granulite",
    "fault_breccia", "cataclasite", "mylonite",
    "hornfels", "spotted_slate"
)

foreach ($rock in $rocks) {
    $name = "geo_$rock"
    $texPath = "${modid}:block/geology/$rock"

    # Update base block model
    $bm = @"
{
  "parent": "minecraft:block/cube_all",
  "textures": {
    "all": "${texPath}"
  }
}
"@
    $bm | Out-File -FilePath "$blockModelDir\$name.json" -Encoding utf8 -NoNewline

    # Update stairs models
    $sname = "${name}_stairs"
    if (Test-Path "$blockModelDir\$sname.json") {
        $stairJson = @"
{
  "parent": "minecraft:block/stairs",
  "textures": {
    "bottom": "${texPath}",
    "side": "${texPath}",
    "top": "${texPath}"
  }
}
"@
        $stairJson | Out-File -FilePath "$blockModelDir\$sname.json" -Encoding utf8 -NoNewline
        @"
{
  "parent": "minecraft:block/inner_stairs",
  "textures": {
    "bottom": "${texPath}",
    "side": "${texPath}",
    "top": "${texPath}"
  }
}
"@ | Out-File -FilePath "$blockModelDir\${sname}_inner.json" -Encoding utf8 -NoNewline
        @"
{
  "parent": "minecraft:block/outer_stairs",
  "textures": {
    "bottom": "${texPath}",
    "side": "${texPath}",
    "top": "${texPath}"
  }
}
"@ | Out-File -FilePath "$blockModelDir\${sname}_outer.json" -Encoding utf8 -NoNewline
    }

    # Update slab models
    $slname = "${name}_slab"
    if (Test-Path "$blockModelDir\$slname.json") {
        @"
{
  "parent": "minecraft:block/slab",
  "textures": {
    "bottom": "${texPath}",
    "side": "${texPath}",
    "top": "${texPath}"
  }
}
"@ | Out-File -FilePath "$blockModelDir\$slname.json" -Encoding utf8 -NoNewline
        @"
{
  "parent": "minecraft:block/slab_top",
  "textures": {
    "bottom": "${texPath}",
    "side": "${texPath}",
    "top": "${texPath}"
  }
}
"@ | Out-File -FilePath "$blockModelDir\${slname}_top.json" -Encoding utf8 -NoNewline
    }

    # Update wall models
    $wname = "${name}_wall"
    if (Test-Path "$blockModelDir\${wname}_post.json") {
        @"
{
  "parent": "minecraft:block/wall_post",
  "textures": {
    "wall": "${texPath}"
  }
}
"@ | Out-File -FilePath "$blockModelDir\${wname}_post.json" -Encoding utf8 -NoNewline
        @"
{
  "parent": "minecraft:block/wall_side",
  "textures": {
    "wall": "${texPath}"
  }
}
"@ | Out-File -FilePath "$blockModelDir\${wname}_side.json" -Encoding utf8 -NoNewline
        @"
{
  "parent": "minecraft:block/wall_side_tall",
  "textures": {
    "wall": "${texPath}"
  }
}
"@ | Out-File -FilePath "$blockModelDir\${wname}_side_tall.json" -Encoding utf8 -NoNewline
    }

    # Update wall item model
    if (Test-Path "$assetRoot\models\item\$wname.json") {
        @"
{
  "parent": "minecraft:block/wall_inventory",
  "textures": {
    "wall": "${texPath}"
  }
}
"@ | Out-File -FilePath "$assetRoot\models\item\$wname.json" -Encoding utf8 -NoNewline
    }
}

Write-Host "Done! Regenerated models for $($rocks.Count) rock types using block/geology textures."