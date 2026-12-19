# MCA Lifetimes

**核心规则：6 个游戏日 = 1 年。** 成年村民的年龄与寿命按这一时间尺度增长，从青年逐渐变老，最终寿终。

MCA Lifetimes 是 **MCA Reborn** 的 Fabric 附属模组，为村民加入年龄与寿命、衰老外观、婚育限制、婴儿喂养、士兵、监狱、中文姓名，以及死亡讣告与墓碑。

当前源码版本：`1.3.0+26.2`（Minecraft 26.2 / Fabric）。

## 主要功能

- **年龄与寿命：** 村民拥有 1–100 岁的年龄；成年后每 6 个游戏日增长 1 岁（儿童沿用 MCA 原生成长阶段）。寿命在 55–100 岁之间按权重随机，到达寿命后自然离世。未接触玩家的村民不会在视野外变老；已发现村民在区块卸载期间也会按世界时钟成长。玩家长期离线后回来，将死亡的村民会获得短暂宽限期。
- **日历与年龄界面：** 每天清晨及登录时提示“第 X 年 · 第 Y 天”；交互界面显示年龄，悬停切换为年龄段（婴儿、幼儿、儿童、少年、成年、青年、中年、老年、高寿）。
- **衰老外观：** 45 岁起头发逐渐变白，80 岁起稀疏，85 岁起秃顶，90 岁进一步变化；女性老年会换成短发而不秃顶。70、80、90 岁更换面部皱纹，55–85 岁肤色逐渐暗沉，60 岁起衣物褪色，75 与 90 岁体型缩小，65 岁起分四档减速，75 岁起无法奔跑，60–90 岁声调逐渐变低。玩家染过的发色与彩虹发色不会被强制变白。
- **婚育限制：** 双方必须成年；男性 22 岁、女性 20 岁起可结婚，年龄差最多 15 岁，3 代以内近亲禁止通婚，玩家与村民结婚同样受适婚年龄限制。生育要求双方成年、非近亲、年龄差不超过 15 岁、无不能生育特质，女性 20–49 岁且不处于流产恢复期。怀孕持续 3 个游戏日，第 4 天开始分娩；交互界面用鸡蛋图标及悬停文字显示怀孕天数。孕期受到实际生命伤害时有 20% 概率流产，流产后需恢复 1 天，累计 3 次流产后终身不孕。
- **婴儿喂养：** 婴儿阶段（出生后的 4 个游戏日）每天需要喂 1 次奶，默认只接受原版牛奶桶，也可通过数据包标签 `mca-age:baby_food` 扩展。可手持牛奶桶潜行右键直接喂，或在交互界面赠送；喂奶会返还空桶并提升好感与心情。出生第一天必须由玩家亲手喂，之后母亲每天上午与傍晚会尝试自动喂奶（需醒着、空闲且在 50 格内，成功率 75%）。连续未喂会依次提示“饿了 / 很饿 / 非常饿”，第 4 天饿死；交互界面用满/空牛奶桶图标提示状态。
- **村民中文名：** 新生成村民默认在中文游戏环境下获得中文名，也可在 Mod Menu 或 `config/mca-age.properties` 的 `chinese-names` 中设为跟随语言、强制中文或强制英文。名字由姓氏与名字组成，男性/女性使用各自名字库，并有一定概率使用复姓。旧存档已有村民不会被强行改成中文名；子女继承父亲姓氏，无父系记录时继承母亲姓氏；玩家手动改名后不会被自动改回。
- **士兵系统：** MCA 的守卫与弓箭手在玩家首次接触后登记为士兵；按累计歼敌数晋升新兵（0–9）、强兵（10–49）、精锐（50–99）、猛将（100–199）、英雄（200+），现役期间获得攻击与生命上限加成，卸甲后保留称号但失去加成。只能招募成年、未怀孕且未满 60 岁的村民；年满 60 岁自动卸甲。交互界面显示军衔与歼敌数；`/mcaage troops` 查看本村现役士兵战功榜。士兵被敌对生物杀死会发布战死讣告，墓碑刻“战死沙场”。
- **监狱系统：** 需本村拥有完整的 `prison` 建筑和一个空床位；每张床关押一名囚犯，刑期为 1 日、3 日、1 年、5 年、10 年或无期（1 年 = 6 游戏日）。仅可关押本村成年、未怀孕村民；服刑期间再次判刑会累加刑期（无期不可累加），也可手动释放。囚犯会被限制在牢房附近，移动速度降低 30%，不能执行移动、换职业、生育、收养、处决、赦免等交互指令。床或监狱失效时会尝试换床，否则自动释放。囚犯死在牢内时，墓碑会被移到牢房外；找不到安全位置则不生成墓碑。
- **死亡讣告与墓碑：** 村民去世时按死因与年龄生成讣告（自然离世、战死、怪物、意外、遇害等）；附近多起死亡合并为摘要，玩家不在场期间去世的村民会在接近或下次登录时补发讣告。墓碑会刻写“永远怀念”或“战死沙场”、姓名、年龄（“夭折 / 年仅 X 岁 / 享年 X 岁”）以及有歼敌记录的士兵歼敌数；玩家自己写下的墓碑文字会被保留。
- **村民编辑器与配置：** 使用 `/mca editor` 可打开 MCA 村民编辑器，调整村民年龄与寿命（上限 100 岁）。更多阈值、概率与开关可在 `config/mca-age.properties` 中调整。

## 环境要求

- Minecraft 26.2 · Fabric · Java 25+
- 必需依赖：MCA Reborn `8.2.2+26.2`（`mca >= 8.2.2 < 8.3.0`）与 Fabric API
- 联机时客户端与服务端都需要安装；单人游戏只需在客户端安装
- Mod Menu 为可选依赖，仅用于切换姓名语言
- 请勿同时保留多个版本的 MCA Lifetimes jar

## 安装

1. 安装 Minecraft 26.2、Fabric Loader、Fabric API 与 MCA Reborn `8.2.2+26.2`。
2. 将 `lifetimes-fabric-1.3.0+26.2.jar` 放入对应实例的 `mods/` 目录。
3. 启动游戏。配置文件会生成在 `config/mca-age.properties`。

## 命令

- `/mcaage troops`：查看当前村庄现役士兵的战功榜（按歼敌数排序）。
- `/mca editor`：打开 MCA 村民编辑器，可调整年龄与寿命。

## 从源码构建

仓库不包含 Minecraft、MCA Reborn、Fabric API 等第三方依赖。构建脚本是 Windows PowerShell 辅助脚本，需要 JDK 25、Python 3、PowerShell 5.1+，以及本地 Minecraft 26.2 整合包和 MCA Reborn 8.2.2+26.2。

设置以下环境变量后执行：

```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-25"
$env:MC_DIR = "$env:APPDATA\.minecraft"
$env:VERSION_NAME = "Fabulously Optimized"   # versions 下的版本目录名
$env:MCA_JAR = "C:\path\to\mca-fabric-8.2.2+26.2.jar"
$env:EXTRA_LIBS = "C:\path\to\fabric-loader.jar;C:\path\to\sponge-mixin.jar;C:\path\to\slf4j-api.jar;C:\path\to\fabric-api-networking.jar;C:\path\to\fabric-api-base.jar;C:\path\to\fabric-api-command-api.jar;C:\path\to\fabric-api-keymapping.jar;C:\path\to\fabric-api-lifecycle.jar;C:\path\to\fabric-api-entity-events.jar;C:\path\to\stubs\classes"

.\build.ps1 -Check    # 语言键、贴图 alpha 与 javac 检查
.\build.ps1           # 输出 build\lifetimes-fabric-1.3.0+26.2.jar
```

`MODS_DIR` 可指定包含 `modmenu-*.jar` 的目录，默认是 `VERSION_NAME/mods`。

## 目录结构

- `src/main/java`：模组逻辑、Mixin 与客户端界面。
- `src/main/resources`：语言文件、贴图、模型、数据结构与 `fabric.mod.json`。
- `tools/check_lang.ps1`：四种语言文件键值一致性检查。
- `tools/make_cp.py`：根据本机 Minecraft、MCA Reborn 与 Fabric 库生成编译 classpath。
- `build.ps1`：Windows 下编译、复制资源并打包 jar。

## 许可与致谢

本项目以 **GPL-3.0-only** 许可发布，完整许可证见 [LICENSE](LICENSE)。

MCA Lifetimes 是非官方附属模组，基于 [MCA Reborn](https://github.com/Luke100000/minecraft-comes-alive) 开发；MCA Reborn 同样采用 GPL-3.0-only 许可。感谢 MCA Reborn 作者与贡献者。