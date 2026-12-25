# 工艺纪元 · T0 试玩 0.1

这里只包含自制网页、游戏内数据包、两份设计开发文档的生成源和测试脚本。没有游戏客户端、服务器、素材包或 NeoForge 成品。

## 在根目录构建

使用 Python 3.11 或 3.12。按 UTF-8 保存所有源文件。

    python -X utf8 build.py

构建只需标准库。输出均在 publish/。运行前请保留本地改稿副本。脚本会重新生成同名输出。数据包中间文件放在 work/river/，请勿手动向该目录加文件。脚本默认运行数据包逻辑模拟，不能替代游戏验收。

## 文件

- work/webbase.py、river.svg、game.html、game.css、game.js 负责独立介绍页和经营试玩。调整时间、产出和研究门槛请看 game.js 的 study、pieces、need、cycle 与 tick。
- work/docs.py、dev.py 生成设计文档和开发指南。dev.py 引入 docs.py 时同时生成两份文档。
- work/datapack.py 生成数据包，请改生成器。项目以 ce_river 为函数命名空间，记分板计数保存在玩家存档中，仅供新测试世界。
- work/test_mc.py 从生成的 ZIP 中加载函数，只支持本包用到的指令子集。模拟不执行音效、标题、粒子、选择器多人逻辑或聊天框点击。
- work/check.py 加速计时验证水力、自主研究和风力、图纸、遗物两种路线。work/test_docs.py 检查文档锚点与屏幕宽度。截图写到 checks/。

## 可选回归测试

    python -m pip install -r requirements.txt
    python -m playwright install chromium
    python -X utf8 work/check.py
    python -X utf8 work/test_docs.py

命令静态检查使用外部的 Java 1.21.1 命令树，下载后放在根目录，命名为 commands.json。参考 https://github.com/misode/mcmeta/tree/1.21.1-summary/commands 。

    curl -fL https://raw.githubusercontent.com/misode/mcmeta/1.21.1-summary/commands/data.json -o commands.json
    python -X utf8 work/verify_pack.py

进入游戏前请先阅读生成的《开发方案与试玩指南》，只在全新单人测试存档中试用。两个试玩不互通。
