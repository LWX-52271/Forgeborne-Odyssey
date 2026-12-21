# Add localization entries for geological rock blocks
$langDir = "D:\mod\1.20.1\forgeborneodyssey\src\main\resources\assets\forgeborneodyssey\lang"

# Map: serializedName -> { en, zh }
$names = @{
    "boulder_conglomerate" = @{ en = "Boulder Conglomerate"; zh = "漂砾砾岩" }
    "conglomerate" = @{ en = "Conglomerate"; zh = "砾岩" }
    "sandstone" = @{ en = "Sandstone"; zh = "砂岩" }
    "siltstone" = @{ en = "Siltstone"; zh = "粉砂岩" }
    "shale" = @{ en = "Shale"; zh = "页岩" }
    "mudstone" = @{ en = "Mudstone"; zh = "泥岩" }
    "claystone" = @{ en = "Claystone"; zh = "黏土岩" }
    "limestone" = @{ en = "Limestone"; zh = "石灰岩" }
    "dolomite" = @{ en = "Dolomite"; zh = "白云岩" }
    "chert" = @{ en = "Chert"; zh = "燧石" }
    "chalk" = @{ en = "Chalk"; zh = "白垩" }
    "granite" = @{ en = "Granite"; zh = "花岗岩" }
    "granodiorite" = @{ en = "Granodiorite"; zh = "花岗闪长岩" }
    "diorite" = @{ en = "Diorite"; zh = "闪长岩" }
    "gabbro" = @{ en = "Gabbro"; zh = "辉长岩" }
    "peridotite" = @{ en = "Peridotite"; zh = "橄榄岩" }
    "basalt" = @{ en = "Basalt"; zh = "玄武岩" }
    "andesite" = @{ en = "Andesite"; zh = "安山岩" }
    "rhyolite" = @{ en = "Rhyolite"; zh = "流纹岩" }
    "tuff" = @{ en = "Tuff"; zh = "凝灰岩" }
    "slate" = @{ en = "Slate"; zh = "板岩" }
    "phyllite" = @{ en = "Phyllite"; zh = "千枚岩" }
    "schist" = @{ en = "Schist"; zh = "片岩" }
    "marble" = @{ en = "Marble"; zh = "大理岩" }
    "quartzite" = @{ en = "Quartzite"; zh = "石英岩" }
    "gneiss" = @{ en = "Gneiss"; zh = "片麻岩" }
    "amphibolite" = @{ en = "Amphibolite"; zh = "斜长角闪岩" }
    "granulite" = @{ en = "Granulite"; zh = "麻粒岩" }
}

$variants = @(
    @{ suffix = ""; enSuffix = ""; zhSuffix = "" },
    @{ suffix = "_stairs"; enSuffix = " Stairs"; zhSuffix = "楼梯" },
    @{ suffix = "_slab"; enSuffix = " Slab"; zhSuffix = "台阶" },
    @{ suffix = "_wall"; enSuffix = " Wall"; zhSuffix = "墙" }
)

foreach ($langFile in @("en_us.json", "zh_cn.json")) {
    $path = "$langDir\$langFile"
    $content = Get-Content $path -Raw -Encoding UTF8
    $isZh = $langFile -eq "zh_cn.json"
    
    $newLines = @()
    $newLines += ""
    
    foreach ($rockName in $names.Keys) {
        $info = $names[$rockName]
        $baseEn = $info.en
        $baseZh = $info.zh
        
        foreach ($v in $variants) {
            $blockName = "geo_${rockName}$($v.suffix)"
            $key = "block.forgeborneodyssey.${blockName}"
            
            if ($isZh) {
                $display = $baseZh + $v.zhSuffix
            } else {
                $display = $baseEn + $v.enSuffix
            }
            
            # Check if key already exists
            if ($content -notmatch "`"$key`"") {
                $newLines += "    `"${key}`": `"${display}`","
            }
        }
    }
    
    if ($newLines.Count -gt 1) {
        # Insert before closing }
        $insertText = ($newLines -join "`r`n") + "`r`n"
        $newContent = $content.TrimEnd() -replace '}(\s*)$', "`r`n${insertText}}"
        $newContent | Set-Content $path -Encoding UTF8 -NoNewline
        Write-Host "Added entries to $langFile"
    } else {
        Write-Host "No new entries needed for $langFile"
    }
}

Write-Host "Done adding localization entries."