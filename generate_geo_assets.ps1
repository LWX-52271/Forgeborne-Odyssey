# Generate geological rock JSON assets for Phase 1
$assetRoot = "D:\mod\1.20.1\forgeborneodyssey\src\main\resources\assets\forgeborneodyssey"
$dataRoot  = "D:\mod\1.20.1\forgeborneodyssey\src\main\resources\data\forgeborneodyssey"
$modid = "forgeborneodyssey"
$ns_root = "${modid}:"

$rocks = @(
    "boulder_conglomerate", "conglomerate", "sandstone", "siltstone", "shale", "mudstone", "claystone",
    "limestone", "dolomite", "chert", "chalk",
    "granite", "granodiorite", "diorite", "gabbro", "peridotite",
    "basalt", "andesite", "rhyolite", "tuff",
    "slate", "phyllite", "schist", "marble", "quartzite",
    "gneiss", "amphibolite", "granulite",
    "fault_breccia", "cataclasite", "mylonite",
    "hornfels", "spotted_slate"
)

$variants = @("", "_stairs", "_slab", "_wall")
$blockstateDir = "$assetRoot\blockstates"
$blockModelDir = "$assetRoot\models\block"
$itemModelDir = "$assetRoot\models\item"
$lootDir = "$dataRoot\loot_tables\blocks"
$textureDir = "$assetRoot\textures\block\geology"

New-Item -ItemType Directory -Force -Path $blockstateDir | Out-Null
New-Item -ItemType Directory -Force -Path $blockModelDir | Out-Null
New-Item -ItemType Directory -Force -Path $itemModelDir | Out-Null
New-Item -ItemType Directory -Force -Path $lootDir | Out-Null
New-Item -ItemType Directory -Force -Path $textureDir | Out-Null

foreach ($rock in $rocks) {
    $name = "geo_$rock"
    $texPath = "${modid}:block/geology/${rock}"

    # Generate simple 16x16 colored placeholder texture
    $texFile = "$textureDir\$rock.png"
    if (-not (Test-Path $texFile)) {
        # Create a minimal 1x1 PNG as placeholder (solid color)
        # We'll later replace with proper textures
    }

    # === Base block ===
    # Blockstate
    $bs = @"
{
  "variants": {
    "": {
      "model": "${modid}:block/${name}"
    }
  }
}
"@
    $bs | Out-File -FilePath "$blockstateDir\$name.json" -Encoding utf8 -NoNewline

    # Block model
    $bm = @"
{
  "parent": "minecraft:block/cube_all",
  "textures": {
    "all": "${texPath}"
  }
}
"@
    $bm | Out-File -FilePath "$blockModelDir\$name.json" -Encoding utf8 -NoNewline

    # Item model
    $im = @"
{
  "parent": "${modid}:block/${name}"
}
"@
    $im | Out-File -FilePath "$itemModelDir\$name.json" -Encoding utf8 -NoNewline

    # Loot table
    $lt = @"
{
  "type": "minecraft:block",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        {
          "type": "minecraft:item",
          "name": "${modid}:${name}"
        }
      ],
      "conditions": [
        {
          "condition": "minecraft:survives_explosion"
        }
      ]
    }
  ]
}
"@
    $lt | Out-File -FilePath "$lootDir\$name.json" -Encoding utf8 -NoNewline

    # === Stairs ===
    $sname = "${name}_stairs"
    $sbs = @"
{
  "variants": {
    "facing=east,half=bottom,shape=inner_left":  { "model": "${modid}:block/${sname}_inner", "y": 270, "uvlock": true },
    "facing=east,half=bottom,shape=inner_right": { "model": "${modid}:block/${sname}_inner" },
    "facing=east,half=bottom,shape=outer_left":  { "model": "${modid}:block/${sname}_outer", "y": 270, "uvlock": true },
    "facing=east,half=bottom,shape=outer_right": { "model": "${modid}:block/${sname}_outer" },
    "facing=east,half=bottom,shape=straight":    { "model": "${modid}:block/${sname}" },
    "facing=east,half=top,shape=inner_left":     { "model": "${modid}:block/${sname}_inner", "x": 180, "uvlock": true },
    "facing=east,half=top,shape=inner_right":    { "model": "${modid}:block/${sname}_inner", "x": 180, "y": 90, "uvlock": true },
    "facing=east,half=top,shape=outer_left":     { "model": "${modid}:block/${sname}_outer", "x": 180, "uvlock": true },
    "facing=east,half=top,shape=outer_right":    { "model": "${modid}:block/${sname}_outer", "x": 180, "y": 90, "uvlock": true },
    "facing=east,half=top,shape=straight":       { "model": "${modid}:block/${sname}", "x": 180, "uvlock": true },
    "facing=north,half=bottom,shape=inner_left":  { "model": "${modid}:block/${sname}_inner", "y": 180, "uvlock": true },
    "facing=north,half=bottom,shape=inner_right": { "model": "${modid}:block/${sname}_inner", "y": 270, "uvlock": true },
    "facing=north,half=bottom,shape=outer_left":  { "model": "${modid}:block/${sname}_outer", "y": 180, "uvlock": true },
    "facing=north,half=bottom,shape=outer_right": { "model": "${modid}:block/${sname}_outer", "y": 270, "uvlock": true },
    "facing=north,half=bottom,shape=straight":    { "model": "${modid}:block/${sname}", "y": 270, "uvlock": true },
    "facing=north,half=top,shape=inner_left":     { "model": "${modid}:block/${sname}_inner", "x": 180, "y": 270, "uvlock": true },
    "facing=north,half=top,shape=inner_right":    { "model": "${modid}:block/${sname}_inner", "x": 180, "uvlock": true },
    "facing=north,half=top,shape=outer_left":     { "model": "${modid}:block/${sname}_outer", "x": 180, "y": 270, "uvlock": true },
    "facing=north,half=top,shape=outer_right":    { "model": "${modid}:block/${sname}_outer", "x": 180, "uvlock": true },
    "facing=north,half=top,shape=straight":       { "model": "${modid}:block/${sname}", "x": 180, "y": 270, "uvlock": true },
    "facing=south,half=bottom,shape=inner_left":   { "model": "${modid}:block/${sname}_inner" },
    "facing=south,half=bottom,shape=inner_right":  { "model": "${modid}:block/${sname}_inner", "y": 90, "uvlock": true },
    "facing=south,half=bottom,shape=outer_left":   { "model": "${modid}:block/${sname}_outer" },
    "facing=south,half=bottom,shape=outer_right":  { "model": "${modid}:block/${sname}_outer", "y": 90, "uvlock": true },
    "facing=south,half=bottom,shape=straight":     { "model": "${modid}:block/${sname}", "y": 90, "uvlock": true },
    "facing=south,half=top,shape=inner_left":      { "model": "${modid}:block/${sname}_inner", "x": 180, "y": 90, "uvlock": true },
    "facing=south,half=top,shape=inner_right":     { "model": "${modid}:block/${sname}_inner", "x": 180, "y": 180, "uvlock": true },
    "facing=south,half=top,shape=outer_left":      { "model": "${modid}:block/${sname}_outer", "x": 180, "y": 90, "uvlock": true },
    "facing=south,half=top,shape=outer_right":     { "model": "${modid}:block/${sname}_outer", "x": 180, "y": 180, "uvlock": true },
    "facing=south,half=top,shape=straight":        { "model": "${modid}:block/${sname}", "x": 180, "y": 90, "uvlock": true },
    "facing=west,half=bottom,shape=inner_left":    { "model": "${modid}:block/${sname}_inner", "y": 90, "uvlock": true },
    "facing=west,half=bottom,shape=inner_right":   { "model": "${modid}:block/${sname}_inner", "y": 180, "uvlock": true },
    "facing=west,half=bottom,shape=outer_left":    { "model": "${modid}:block/${sname}_outer", "y": 90, "uvlock": true },
    "facing=west,half=bottom,shape=outer_right":   { "model": "${modid}:block/${sname}_outer", "y": 180, "uvlock": true },
    "facing=west,half=bottom,shape=straight":      { "model": "${modid}:block/${sname}", "y": 180, "uvlock": true },
    "facing=west,half=top,shape=inner_left":       { "model": "${modid}:block/${sname}_inner", "x": 180, "y": 180, "uvlock": true },
    "facing=west,half=top,shape=inner_right":      { "model": "${modid}:block/${sname}_inner", "x": 180, "y": 270, "uvlock": true },
    "facing=west,half=top,shape=outer_left":       { "model": "${modid}:block/${sname}_outer", "x": 180, "y": 180, "uvlock": true },
    "facing=west,half=top,shape=outer_right":      { "model": "${modid}:block/${sname}_outer", "x": 180, "y": 270, "uvlock": true },
    "facing=west,half=top,shape=straight":         { "model": "${modid}:block/${sname}", "x": 180, "y": 180, "uvlock": true }
  }
}
"@
    $sbs | Out-File -FilePath "$blockstateDir\$sname.json" -Encoding utf8 -NoNewline

    # Stairs model
    @"
{
  "parent": "minecraft:block/stairs",
  "textures": {
    "bottom": "${texPath}",
    "side": "${texPath}",
    "top": "${texPath}"
  }
}
"@ | Out-File -FilePath "$blockModelDir\$sname.json" -Encoding utf8 -NoNewline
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

    # Stairs item model
    @"
{
  "parent": "${modid}:block/${sname}"
}
"@ | Out-File -FilePath "$itemModelDir\$sname.json" -Encoding utf8 -NoNewline

    # Stairs loot table
    @"
{
  "type": "minecraft:block",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        {
          "type": "minecraft:item",
          "name": "${modid}:${sname}"
        }
      ],
      "conditions": [
        {
          "condition": "minecraft:survives_explosion"
        }
      ]
    }
  ]
}
"@ | Out-File -FilePath "$lootDir\$sname.json" -Encoding utf8 -NoNewline

    # === Slab ===
    $slname = "${name}_slab"
    $slbs = @"
{
  "variants": {
    "type=bottom": {
      "model": "${modid}:block/${slname}"
    },
    "type=double": {
      "model": "${modid}:block/${name}"
    },
    "type=top": {
      "model": "${modid}:block/${slname}_top"
    }
  }
}
"@
    $slbs | Out-File -FilePath "$blockstateDir\$slname.json" -Encoding utf8 -NoNewline

    # Slab model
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

    # Slab item model
    @"
{
  "parent": "${modid}:block/${slname}"
}
"@ | Out-File -FilePath "$itemModelDir\$slname.json" -Encoding utf8 -NoNewline

    # Slab loot table
    @"
{
  "type": "minecraft:block",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        {
          "type": "minecraft:item",
          "name": "${modid}:${slname}"
        }
      ],
      "conditions": [
        {
          "condition": "minecraft:survives_explosion"
        }
      ]
    }
  ]
}
"@ | Out-File -FilePath "$lootDir\$slname.json" -Encoding utf8 -NoNewline

    # === Wall ===
    $wname = "${name}_wall"
    $wbs = @"
{
  "multipart": [
    {   "when": { "up": "true" },
        "apply": { "model": "${modid}:block/${wname}_post" }
    },
    {   "when": { "north": "low" },
        "apply": { "model": "${modid}:block/${wname}_side", "uvlock": true }
    },
    {   "when": { "east": "low" },
        "apply": { "model": "${modid}:block/${wname}_side", "y": 90, "uvlock": true }
    },
    {   "when": { "south": "low" },
        "apply": { "model": "${modid}:block/${wname}_side", "y": 180, "uvlock": true }
    },
    {   "when": { "west": "low" },
        "apply": { "model": "${modid}:block/${wname}_side", "y": 270, "uvlock": true }
    },
    {   "when": { "north": "tall" },
        "apply": { "model": "${modid}:block/${wname}_side_tall", "uvlock": true }
    },
    {   "when": { "east": "tall" },
        "apply": { "model": "${modid}:block/${wname}_side_tall", "y": 90, "uvlock": true }
    },
    {   "when": { "south": "tall" },
        "apply": { "model": "${modid}:block/${wname}_side_tall", "y": 180, "uvlock": true }
    },
    {   "when": { "west": "tall" },
        "apply": { "model": "${modid}:block/${wname}_side_tall", "y": 270, "uvlock": true }
    }
  ]
}
"@
    $wbs | Out-File -FilePath "$blockstateDir\$wname.json" -Encoding utf8 -NoNewline

    # Wall model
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

    # Wall item model
    @"
{
  "parent": "minecraft:block/wall_inventory",
  "textures": {
    "wall": "${texPath}"
  }
}
"@ | Out-File -FilePath "$itemModelDir\$wname.json" -Encoding utf8 -NoNewline

    # Wall loot table
    @"
{
  "type": "minecraft:block",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        {
          "type": "minecraft:item",
          "name": "${modid}:${wname}"
        }
      ],
      "conditions": [
        {
          "condition": "minecraft:survives_explosion"
        }
      ]
    }
  ]
}
"@ | Out-File -FilePath "$lootDir\$wname.json" -Encoding utf8 -NoNewline
}

Write-Host "Done! Generated assets for $($rocks.Count) rock types."