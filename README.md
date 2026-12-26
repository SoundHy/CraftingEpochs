# 工艺纪元 · Crafting Epochs

> **开发分支 0.5.0-dev**　[农夫手套、陶瓷、远行餐食与个人行囊试玩指引](mod/README.md) · [开发版构建](https://github.com/SoundHy/CraftingEpochs/actions/workflows/mod.yml?query=branch%3Adev%2Ft0-gate)。请新建实例与测试世界。下方下载链接保留给 v0.2.0 试玩组。

**T0 手工业时代 · 河谷工坊　|　原生 Mod v0.2.0**

[下载 JAR](https://github.com/SoundHy/CraftingEpochs/releases/download/v0.2.0/CraftingEpochs-1.21.1-0.2.0.jar) · [含说明的试玩包](https://github.com/SoundHy/CraftingEpochs/releases/download/v0.2.0/CraftingEpochs-0.2.0-Playtest.zip) · [安装与配方](https://github.com/SoundHy/CraftingEpochs/blob/v0.2.0/mod/README.md) · [源码](mod/) · [问题反馈](https://github.com/SoundHy/CraftingEpochs/issues/new?template=playtest.md)

使用 Minecraft Java 1.21.1、Java 21 和 NeoForge 21.1.217。把 JAR 放进实例的 `mods` 目录，建议新建世界。研发台用工作台 ×1、铁锭 ×1、木板 ×2 无序合成。右键加工机侧面装入木轴和铁件，空手按住正面摇柄约四秒即可制齿。水车紧贴加工机，正下方引入流动水即可接手。

当前原生版只开放第一条产线。网页和数据包保留独立的早期流程，存档不互通。

## v0.1.0 百工之门 · 旧版试玩

从河边的小工坊起步，做出第一枚齿轮，再让水车接手。趁研究进行时去聚落找图纸、到旧泵站收集遗物。最后搭好门楼，点燃蒸汽时代的第一台锅炉。

![河谷水车工坊](work/river.svg)

### 旧版下载

**[下载 v0.1.0 完整试玩包](https://github.com/SoundHy/CraftingEpochs/releases/download/v0.1.0/CraftingEpochs-Playtest-v0.1.0.zip)**　·　[版本说明](https://github.com/SoundHy/CraftingEpochs/releases/tag/v0.1.0)　·　[提交试玩反馈](https://github.com/SoundHy/CraftingEpochs/issues/new?template=playtest.md)

| 想玩什么 | 下载 | 怎么开始 |
| --- | --- | --- |
| 浏览器经营试玩 | [介绍与小游戏](publish/工艺纪元_玩法介绍与河谷试玩.html) | 下载 HTML 后用浏览器打开，点「试玩百工之门」。无需登录或安装，进度保存在当前浏览器。 |
| 游戏里搭门楼 | [Minecraft Java 1.21.1 数据包](publish/CraftingEpochs_T0_1.21.1.zip) | 原样保留这个 ZIP，按下方步骤装入全新的单人测试世界。 |
| 看施工图 | [试玩指南和开发方案](publish/工艺纪元_开发方案与试玩指南_v1.0.html) | 下载后用浏览器打开，第 2 节有方位图和五层用料。 |

在 GitHub 文件页看见代码时，请点 **Download raw file** 下载。也可打开 **Releases** 获取试玩包。浏览器版和游戏内版不互通存档，试玩终点为 T1 点火，没有实际的蒸汽维度传送。

### 旧版数据包安装与建造

1. 打开 **Java 版 1.21.1**，新建单人测试世界，推荐超平坦、和平、生存。在创建世界的「数据包」界面拖入并启用 `CraftingEpochs_T0_1.21.1.zip`。也可以退出新世界后将它放入该存档的 `datapacks` 目录，再重新进入。请勿安装仓库的整个 Source code ZIP。
2. 进世界等一秒，在聊天栏输入 `/trigger ce_river`。点「测试物资」领一次工具与材料，再点「施工图」。无须管理员权限。
3. 面朝正北（Z 减小），挖东西方向一行四格、深一格的槽。从左到右依次为**水源、木桶、工作台、普通熔炉**，顶部与周围地面齐平。先放方块，最后倒水。
4. 站在工作台顶面点「执行本步」，8 秒后再点一次制作手摇齿轮。保持站位，工坊会消耗 2 铜锭分两批加工。达标后进入约 10 秒的门楼研究。
5. 以工作台为中心，向北空一排，在北侧第 2 格搭门楼。底层在地面上铺 5 圆石，中间三层两端各放 1 橡木原木，正中 3×3 留空气。第五层用 5 块橡木木板封顶。
6. 回到工作台顶，点「执行本步」验收，修完提示的错误再试。验收后再点一次点火。看见「T1 蒸汽时代」即通关。

按钮无法点击时，用 `/trigger ce_river set 1` 查看任务。将数字换成 2 领取物资、3 执行本步、4 查看施工图。

## 帮忙测什么

- 网页版任选水车或风车。第一次知道要做什么吗？走村庄图纸路线后，能看懂还欠哪些生产条件吗？
- 游戏内版故意搭错一格，看看报错能否帮你定位并修好。试试取走水源再放回。记录能否正常点火。
- 在 **Issues → New issue → 试玩反馈** 提交设备、版本、卡住的步骤和实际结果。截图请遮挡个人信息。

网页已做两条路线的自动化测试。数据包已通过命令静态检查和简化逻辑模拟，仍需要实际 Minecraft 客户端测试。请勿用于重要存档。

## 设计与开发

- [全局系统与 T0 设计文档](publish/工艺纪元_全局与T0设计文档_v1.0.html)包含五时代规划、下界与末地、团队、科研、装备和工业机制。
- [构建与回归测试](DEVELOPMENT.md)包含生成脚本说明。使用 Python 3.11 或 3.12 运行 `python -X utf8 build.py` 可重新生成发布文件并执行数据包逻辑模拟。
- 当前为独立开发的非官方试玩项目，与 Mojang 或 Microsoft 没有隶属关系，不含游戏程序。
