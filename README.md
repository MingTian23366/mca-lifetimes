# MCA Lifetimes

**核心规则：6 个游戏日 = 1 年。** 村民的年龄增长、寿命、衰老、适婚年龄、学龄阶段与毕业时间均按这一时间尺度推进。

MCA Lifetimes 是 **MCA Reborn** 的 Fabric 附属模组，围绕村民从出生到寿终的一生，扩展了中文姓名、年龄与寿命、衰老外观、婚育家庭、婴儿喂养、教育、士兵、监狱、死亡讣告与墓碑等玩法。

当前源码版本：`1.3.0+26.2`（Minecraft 26.2 / Fabric）。

## 主要功能

- **年龄与寿命：** 每个村民拥有 1–100 岁的真实年龄，寿命默认在 80–100 岁之间；达到寿命上限后自然死亡。年龄会影响外观、体型、移动速度、作息与社交。
- **衰老外观：** 45 岁起，村民的头发会逐渐变白，老年村民拥有独立的面部、发型、白发与秃顶外观；衣服随年龄褪色，身体比例与移动速度随年龄变化。玩家染过的发色会被保留。
- **婚育与家庭：** 结婚与生育设有成年年龄、男女适婚年龄、最大年龄差与近亲限制；包含怀孕、分娩、孕期受伤流产、多次流产后不孕与生育上限规则。新增家族名与族谱排行，支持族谱缩放和同族重名处理。
- **婴儿喂养：** 1 岁婴儿每天需要喝奶，默认识别原版牛奶桶；可使用牛奶桶潜行右键或在交互界面赠送。连续多天未喂会逐步出现饥饿警告，并在第 4 天死亡。出生第一天需要玩家亲手喂奶，之后母亲会在一定范围内自动喂奶。
- **教育系统：** 新增幼儿园、小学、中学、高中与大学五种学校建筑，可通过蓝图识别并按床位招收对应年龄段的学生。毕业后获得永久学历；中途离开不影响毕业，学校失效时学生自动回家。
- **士兵系统：** 可招募本村成年村民成为士兵，拥有军衔、战功记录与攻防加成；支持编制查询与退伍，阵亡与老兵信息会进入战功榜。
- **监狱系统：** 成年村民可被判处不同刑期并关押进监狱，支持刑期叠加、床位占用、刑满或手动释放、监狱减速与囚犯交互限制；未成年人不能关押。
- **死亡讣告与墓碑：** 村民死亡后会生成讣告并留下墓碑，记录姓名、年龄、家族与生平信息；支持旧墓碑兼容与监狱内墓碑清理。
- **村民中文名：** 新生成村民自动获得中文名，旧存档村民保持原名；子女继承父亲姓氏（无父系记录时继承母亲姓氏）；玩家手动改名受保护；同族重名会添加“Ⅱ”“Ⅲ”等标记。

## 环境要求

- Minecraft 26.2 · Fabric · Java 25+
- 必需依赖：MCA Reborn `8.2.2+26.2`（`mca >= 8.2.2 < 8.3.0`）与 Fabric API
- 联机时客户端与服务端都需要安装；单人游戏只需在客户端安装
- 请勿同时保留多个版本的 MCA Lifetimes jar

## 安装

1. 安装 Minecraft 26.2、Fabric Loader、Fabric API 与 MCA Reborn `8.2.2+26.2`。
2. 将 `lifetimes-fabric-1.3.0+26.2.jar` 放入对应实例的 `mods/` 目录。
3. 启动游戏。配置文件会生成在 `config/mca-age.properties`。

## 命令

- `/mcaage` 系列命令：查看婴儿状态、军队战功与学校信息等。
- `/mca editor`：打开 MCA 村民编辑器，可调整年龄、性别与基因。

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

`MODS_DIR` 可指定包含 `modmenu-*.jar` 的目录，默认是 `VERSION_NAME/mods`。Mod Menu 是软依赖，仅在设置界面使用。

## 目录结构

- `src/main/java`：模组逻辑、Mixin 与客户端界面。
- `src/main/resources`：语言文件、贴图、模型、数据结构与 `fabric.mod.json`。
- `tools/check_lang.ps1`：四种语言文件键值一致性检查。
- `tools/make_cp.py`：根据本机 Minecraft、MCA Reborn 与 Fabric 库生成编译 classpath。
- `build.ps1`：Windows 下编译、复制资源并打包 jar。

## 许可与致谢

本项目以 **GPL-3.0-only** 许可发布，完整许可证见 [LICENSE](LICENSE)。

MCA Lifetimes 是非官方附属模组，基于 [MCA Reborn](https://github.com/Luke100000/minecraft-comes-alive) 开发；MCA Reborn 同样采用 GPL-3.0-only 许可。感谢 MCA Reborn 作者与贡献者。