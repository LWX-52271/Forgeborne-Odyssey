# -*- coding: utf-8 -*-
"""修正 docs 里被 shell 吃掉的「烧成陶模」小节：整段删掉重写。"""
import io

PATH = "docs/TECH_SPEC_CASTING_M3.md"
HEAD = "### \u70e7\u6210\u9676\u6a21\uff082026-11-15 \u8865\uff09"

SECTION = """### \u70e7\u6210\u9676\u6a21\uff082026-11-15 \u8865\uff09

- \u5e8f\uff1a\u96d5\u51fa\u6ce5\u6a21 \u2192 \u667e\u6652\u67b6\u9634\u5e72 \u2192 **\u7ad6\u7a74\u5347\u7130\u7a91\u7119\u70e7\u6210\u9676\u6a21** \u2192 \u624d\u80fd\u6302\u7089\u53e3\u3002\u6ce5\u6a21\u76f4\u63a5\u4e0a\u7089\u53e3\u4f1a\u5854\uff08\u751f\u571f\u9047\u70ed\u5c31\u6563\uff09\u3002
- \u7a91\u5185\u6761\u4ef6\u4e0e\u9676\u82af\u4e00\u81f4\uff1a\u6c27\u5316\u6c14\u6c1b\uff08`oxy > 30`\uff09\u4e14 `temp > 850`\uff1b\u672a\u665e\u5e72\u5c31\u5165\u7a91\u5fc5\u5b9a\u70b8\u6210 2 \u4e2a\u788e\u9676\u7247\uff08\u4e0d\u662f\u6982\u7387\uff09\u3002
- \u5b9e\u73b0\uff1a`PitKilnBlockEntity.getResultForSlot` \u65b0\u589e `MOLD_MASTER` \u5206\u652f\uff0c\u51fa\u7a91\u65f6 `BronzeCasting.markFired()` \u6253 `MoldFired` \u6807\u8bb0\uff0c\u578b\u5f0f\u539f\u6837\u5e26\u8fc7\u53bb\u3002
- \u4e09\u6001\u5916\u89c2\uff1a\u6e7f\uff08`Dried=false`\uff09/ \u5e72\uff08`Dried`\uff09/ \u5df2\u7119\u70e7\uff08`MoldFired`\uff09\u3002\u540d\u5b57\uff1a`%s\u6bcd\u6a21` \u2192 `%s\u9676\u6a21`\uff08`mold_master.named_fired`\uff09\uff1b\u8d34\u56fe custom_model_data 1..5 \u4e3a\u6ce5\u6a21\u30016..10 \u4e3a\u9676\u6a21\uff08`gen_master_from_bronze.py` \u53e6\u51fa\u4e00\u5957\u504f\u7ea2\u8272\u5e26\uff09\u3002
- \u7089\u53e3 `hangMold` \u68c0\u67e5\u987a\u5e8f\uff1a\u578b\u5f0f \u2192 \u5e72 \u2192 \u70e7 \u2192 \u5df2\u6302\uff1b\u5bf9\u5e94 `MOLD_NO_FORM / MOLD_WET / MOLD_UNFIRED / MOLD_FULL`\u3002
- JEI \u5751\u7a91\u6761\u76ee\u65b0\u589e\u300c\u6bcd\u6a21 \u2192 \u9676\u6a21\u300d\uff1b\u624b\u518c casting \u7b2c 2 \u9875\u540c\u6b65\u6539\u53e3\u3002
"""

with io.open(PATH, encoding="utf-8") as f:
    text = f.read()

idx = text.find(HEAD)
if idx < 0:
    raise SystemExit("section not found")
# 这一段就是文件末尾
text = text[:idx].rstrip("\n") + "\n\n" + SECTION
with io.open(PATH, "w", encoding="utf-8", newline="\n") as f:
    f.write(text)
print("rewritten, lines:", len(text.splitlines()), "fffd:", text.count("\ufffd"))
