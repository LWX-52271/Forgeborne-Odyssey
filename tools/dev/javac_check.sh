#!/usr/bin/env bash
# 单文件/少量文件的离线编译检查（不跑 gradle）。用法：
#   bash tools/dev/javac_check.sh src/main/java/.../LandformLocator.java ...
# 依赖：本机 gradle 缓存里的 mapped forge jar + 若干 Forge 依赖。
set -euo pipefail
cd "$(dirname "$0")/../.."

MAPPED="C:/Users/86134/.gradle/caches/forge_gradle/minecraft_user_repo/net/minecraftforge/forge/1.20.1-47.2.0_mapped_official_1.20.1/forge-1.20.1-47.2.0_mapped_official_1.20.1.jar"
MODS="C:/Users/86134/.gradle/caches/modules-2/files-2.1"
BRIGADIER="$MODS/com.mojang/brigadier/1.1.8/5244ce82c3337bba4a196a3ce858bfaecc74404a/brigadier-1.1.8.jar"
LOG4J="$MODS/org.apache.logging.log4j/log4j-api/2.19.0/ea1b37f38c327596b216542bc636cfdc0b8036fa/log4j-api-2.19.0.jar"
EVENTBUS="$MODS/net.minecraftforge/eventbus/6.0.5/699143dd438431d06b57416944f7cedbe52e1475/eventbus-6.0.5.jar"
FMLCORE="$MODS/net.minecraftforge/fmlcore/1.20.1-47.2.0/ffd3c6debac0a388c9e33ac43c9f5eafb91cb466/fmlcore-1.20.1-47.2.0.jar"
FMLLOADER="$MODS/net.minecraftforge/fmlloader/1.20.1-47.2.0/7811231940c0a8b6008453bbc64fdf7fa1280fe9/fmlloader-1.20.1-47.2.0.jar"
JFL="$MODS/net.minecraftforge/javafmllanguage/1.20.1-47.2.0/7f9181f85acc66547685a72020713fc8cbde98/javafmllanguage-1.20.1-47.2.0.jar"
DFU="$MODS/com.mojang/datafixerupper/6.0.8/3ba4a30557a9b057760af4011f909ba619fc5125/datafixerupper-6.0.8.jar"
# 注解库：不少类用 org.jetbrains.annotations / javax.annotation（@Nullable 等），不带上会报一堆假错
ANNOT="$MODS/org.jetbrains/annotations/24.0.1/13c5c75c4206580aa4d683bffee658caae6c9f43/annotations-24.0.1.jar"
JSR305="$MODS/com.google.code.findbugs/jsr305/3.0.2/25ea2e8b0c338a877313bd4672d3fe056ea78f0d/jsr305-3.0.2.jar"
# JEI：client/jei 下的类要它才能编译
JEI_API="$MODS/mezz.jei/jei-1.20.1-forge-api/15.2.0.27/38509b797600720ad115612578d4c569f459f0d5/jei-1.20.1-forge-api-15.2.0.27.jar"
JEI_COMMON="$MODS/mezz.jei/jei-1.20.1-common-api/15.2.0.27/a8b71df8d9a72b056ee8ad243767a844f731dc8b/jei-1.20.1-common-api-15.2.0.27.jar"
JEI_FORGE="$MODS/mezz.jei/jei-1.20.1-forge/15.2.0.27/a565f2e31fc2bbe6f297a4ca25241cbfd704ef6b/jei-1.20.1-forge-15.2.0.27.jar"
# GeckoLib：所有 GeoBlockEntity / AnimationController 的类都要它
GECKOLIB="$MODS/software.bernie.geckolib/geckolib-forge-1.20.1/4.8.4/35153b92ee86becebbf3b0b2559e2bc9ee8d16fb/geckolib-forge-1.20.1-4.8.4.jar"
# netty：network/ 下的包类收 data 时用 FriendlyByteBuf（内部就是 io.netty.buffer.ByteBuf）
NETTY_BUFFER="$MODS/io.netty/netty-buffer/4.1.82.Final/a544270cf1ae8b8077082f5036436a9a9971ea71/netty-buffer-4.1.82.Final.jar"
NETTY_COMMON="C:/Users/86134/.gradle/caches/modules-2/files-2.1/io.netty/netty-common/4.1.82.Final/22d148e85c3f5ebdacc0ce1f5aabb1d420f73f3/netty-common-4.1.82.Final.jar"
# 客户端类：@OnlyIn 用的 net.minecraftforge.api.distmarker.Dist 只被打进 mergetool-api，
# PoseStack.mulPose 的 org.joml 也要单独补
MERGETOOL="$MODS/net.minecraftforge/mergetool/1.1.7/aa7c6d9d187d585a8a215c288d65b0038be80b2a/mergetool-1.1.7-api.jar"
JOML="$MODS/org.joml/joml/1.10.5/22566d58af70ad3d72308bab63b8339906deb649/joml-1.10.5.jar"
FASTUTIL="$MODS/it.unimi.dsi/fastutil/8.5.9/bb7ea75ecdb216654237830b3a96d87ad91f8cc5/fastutil-8.5.9.jar"

OUT=_javac_check/out
# 不做清理（rm -rf / find -delete 会被沙箱安全网拦）：编译产物只是自己看，旧 class 不影响编译
mkdir -p "$OUT"

# 注意：classpath 用分号分隔（javac 在 Windows 上认分号），且必须躲开 git-bash 的路径转换。
CP="build/classes/java/main;$MAPPED;$BRIGADIER;$LOG4J;$EVENTBUS;$FMLCORE;$FMLLOADER;$JFL;$DFU;$ANNOT;$JSR305;$JEI_API;$JEI_COMMON;$JEI_FORGE;$GECKOLIB;$NETTY_BUFFER;$NETTY_COMMON;$MERGETOOL;$JOML;$FASTUTIL"

MSYS2_ARG_CONV_EXCL='*' javac -encoding UTF-8 -nowarn -proc:none -cp "$CP" -d "$OUT" "$@"
echo "javac OK: $*"
