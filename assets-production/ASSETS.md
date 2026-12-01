# 石墨台 D2｜资产生产与接入

**状态：Editor 6.3.7 已出包，Builder 可接入；原生材质、裁切与玩法证据待 Builder/Critic。** 此页是唯一资产交接入口，不是产品验收。

## Builder 先看：交付文件和加载键

- 同名文件：[graphite-d2.bundle](delivery/graphite-d2.bundle)（58,598 B）＋ [graphite-d2.scenes.json](delivery/graphite-d2.scenes.json)（56,445 B，schema `0.1`）；[直接打包来源回执](delivery/graphite-d2.provenance.json)：`packageGate.status=pass`、`sceneManifestWritten=true`、`acceptedSceneMatched=true`。文件 SHA-256 与工具返回一致。
- **`runtimeSceneKey = Scenes/D2Board`**（不是 `D2Board`、GUID 或带 `.usda` 的路径）。入口与唯一打包场景 `Sources/Scenes/D2Board.usda`。根只有 `Root/WellOrigin` 与 `Root/SoftKey`；调试色样场景不在包里。打包使用 `pack_editor_bundle` 显式指定上述单一场景、GUI、版本 6.3.7。应将同名对放入 `app/src/main/assets/`，APK 检查 `assets/graphite-d2.bundle` 外层未受压缩；应用加载和 SDK 可见性未在资产生产中执行。
- **有清单警告，非无警告出包。** 工具摘要总计 25 条并截断；保存的场景条目为 24 条 `MATERIAL_NOT_IN_BUNDLE`（余下一条未能从摘要和清单定位）。[归档与别名核对](evidence/bundle-check.json) 验证 18 个成员均可解读到原长，归档声明 export 6.3.0、minCompatible 6.1.0（不是 App 实测）。这 24 条，指的是清单摘要找不到 `Scenes/D2Board/D2Well/Looks/...`。实查 bundle 归档可列出 3 个 `.mesh.data`、12 个 `.materialinstance.data` 与 1 个 `.scene.data`；`AssetInfo.json` 为 protobuf，列出 `Scenes/D2Board/Root/WellOrigin/Looks/...` 下全部 12 个材质，且均列在场景依赖中。证据支持“清单索引别名不一致”，不支持“实包无材质”，也不能据此保证原生绑定正确。若原生井变灰，先报告首帧与加载日志，再对照备用 [D2Well.glb](models-r1/D2Well.glb)（同尺寸、同材质分组，非首选路径）。
- 本次是单资产直接打包，不是托管 Editor Run；未返回 `packagingResult.handoff`、reportPath 或 `.handoff.md`。没有可引用的 v2.0 frontmatter、意图报告或托管 `reviewVerdict`；未跳过生产，包交付以实际回执为准。

启动证据：`editor doctor` 选中 6.3.7；`ensure_editor_ready` 返回 `ready/gui`、PID `25624`、端口 `64508`、MCP 已连通；`list_project_scenes` 读到本目录 [GraphiteD2.spatialproject](GraphiteD2/GraphiteD2.spatialproject) 的初始 `Sources/Scenes/Hi.usda`，场景 GUID `c26d6eee-4b7f-40c9-9f0f-fbef52ae7320`（不是加载键）。[网格生成器](build_mesh_specs.py) 输出 1,560 三角形的井、每个 156 三角形的共享棋子轮廓；[井导出校验](models-r1/D2Well.receipt.json)、[色样索引](mesh-r1/palette-srgb.json)。

直接生产范围：精确尺寸的单一浅井组件、独立可复用棋子几何及色样。使用本地 Spatial Editor 6.3.7 导入、检查和打包；不启动新的 App Run，不操作真机、不发布。无 UI、房间、背景、棋局或示例堆叠进入游戏资产。

已看 [D2 功能交接](../design/design-doc.md#空间锚点外观与资产交接)、[斜角造型](../design/screenshots/scene-study.png)、[实际布局](../design/screenshots/playing.png)、[Preview](../design/preview.html)、[区域索引](../design/preview-regions.json) 和原图 [R23](../design/assets/reference-r23.png)／[M2](../design/assets/reference-metal-m2.png)／[A2](../design/assets/reference-acrylic-a2.png)。R23 取高辨识色块／深中性对比；M2 取深结构／窄亮边；A2 只取饱和宽面、明边和暗侧。斜角图负责井唇和倒角，playing 负责真实面板比例与留白；均不进入材质纹理。

井已加入 [D2Board.usda](GraphiteD2/Sources/Scenes/D2Board.usda) 并实测根 `Root/WellOrigin` 为单位缩放、无旋转、位置 `(0,0,0)`；Editor bounds 为 `[-.1835,-.3485,-.045]…[+.1835,+.3485,+.0025]` m。九个 USDZ 已落盘至 `GraphiteD2/Sources/AI-Asset/`。应用的固定 744×654×120 dp 不可照抄 Editor 刚切 Volume 时的默认 960³ dp（Editor 设置回读约 .0008 m/dp；App 仍须验证实尺）。

## 坐标、体积与运动安全

- 共享设计坐标：井中心 `(0,0,0)`，+X 右、+Y 上、+Z 向人；`p=.032 m`，格心 `((col−4.5)p,(9.5−row)p,0)`。USD 是 Y-up、右手系、1 m/unit；所有 200 个格心均与公式匹配。井 pivot 用 `Root/WellOrigin`，不是壳体包围盒中心。其 `Geometry/Shell`、`Geometry/Grid_10x20`、`Geometry/ThreeLowLightInlays` 均同原点；三条装饰可独立隐藏，不能删壳上的格缝底。路径在 USD 中有前导 `/`，manifest 显示没有。它们不是 200 个可互动实体。
- 井壳 `367×697 mm`；开口 `320×640 mm`，内角圆角半径 2.3 mm；格地面 z=0，格缝背板 z=−0.65 mm；后缘 −45 mm；前唇 +2 mm（装饰顶 +2.5 mm）。外壳、开口、格距同一缩放。格体 pivot 在自己的格心基面，棋子 XY 外廓 28×28 mm，正面平面区域约 24×24 mm，由 2 mm 窄倒角围合；z=+1.5…+14 mm，无需另加 z 偏移。边列/底行外轮廓离内壁约 2 mm，格间 4 mm。活动块转动应先由规则算合法新格，再平移各小格；不要让 28 mm 方格在板缘原地连续自转/外扩跨缝，除非另做安全夹取。
- 建议活动白边画在棋子正面内缘（例如 XY 单轴绝对值 ≤13.5 mm，z 约 +14.2…+14.6 mm）；不要加厚整个棋子。幽灵落点只在未占格绘制，优先 28 mm 内的细虚线，z=+1 mm，勿挤入底面或厚到接触棋子底。消行线建议截在 `|x|≤158 mm`，使用淡青短时淡出；若希望井地面线，可取 z≈+1 mm，若要穿过压实后新格的可见性，改在正面前方约 z=+14.4 mm 并仅限瞬态；两种位置都须验证，不要误称本包已有反馈。暖色失败缘由 App 管理，留在井唇，不替换内格。
- 组合投影在固定 `744×654×120 dp` 的单 Volume 内：井中心 x=−177 dp，面板中心 x=+172 dp，均 y=0；井壳/开口 310×588 / 270×540 dp，右面板 320×574 dp，水平间隙 34 dp；面板设计面 z=+4 mm（井局部米）。用实测的 `dp→世界` 相对于设计标尺 `.032/27 m/dp` 整体等比换算。若 App 实测同 Editor `.0008 m/dp`，试摆缩放系数约 `.675`，棋子、反馈、井须共用，面板按原生 dp 构造；不要逐格纠偏。对称裁切的设计等效深度约 `±71.1 mm`，井后最少 26.1 mm，棋子前有 57.1 mm（未计 App 选择的 panel 深度、SDK 原点）。**manifest 的 Editor 自动适配 `458×870×320 dp` 只是单井包络，不能照抄为 App Volume 规格。**
- [组合几何检查](evidence/geometry-check.json)：按面板无厚度的设计面、1.4/1.6/1.8 m 及偏航 −15°/0°/+15° 计算，面对面实尺间隙 40.5 mm，投影等效间隙最小约 27.8 mm。边格贴底虚线到井唇的取样视线尚有约 1.46 mm 余量。右侧实际控制台、容器和射线焦点不在 Editor 交付中，最终须在同一个原生 Volume 实测。

## 棋子和灯光

- 可复用 [中性 USDZ](models-r1/D2TileNeutral.usdz)／[GLB](models-r1/D2TileNeutral.glb) 与同一轮廓的七色变体： [T 紫](models-r1/D2TileT.glb)、[O 黄](models-r1/D2TileO.glb)、[I 青](models-r1/D2TileI.glb)、[L 橙](models-r1/D2TileL.glb)、[J 蓝](models-r1/D2TileJ.glb)、[S 绿](models-r1/D2TileS.glb)、[Z 红](models-r1/D2TileZ.glb)，同目录也有 USDZ/源 USD/导出回执。独立模型不含棋局、占用、队列或变色行为；Builder 可依格子类型实例化相应模型（同轴同 pivot），避免依赖未验证的运行时重染。另一方案按 [sRGB 色板](mesh-r1/palette-srgb.json) 与 [生成器](build_mesh_specs.py) 的 5 材质分组设置动态外观；需验证 SDK 是否能独立改材质及实例共享边界。**无 ShaderGraph runtime 参数契约**：使用不透明 `UsdPreviewSurface`／GLB metallic-roughness；`Face`、`Side`、`BevelShadow`、`BevelKey`、`BevelFill` 是材质名，不是参数。高光不是荧光或透射。七色 USDZ 已在 Editor 实看，GLB 与 USD 来自同一 MeshSpec；App 端读取 GLB 或 USDZ 与运行时资源开销未实测。
- 场景作者灯只有 `Root/SoftKey`，Directional、750 lux、RGBA `(1,.97,.93,1)`，从左上前朝原点，方向 `(0.243,−0.334,−0.911)`，投影已开启（auto，bias 约 .01）；无其余灯、HDRI、球幕或房间。窄边与暗侧也由几何/材质色差提供，不依赖照明强度保证识别。Editor 特写见短的接触投影，软度不能量化或保证在 App 一致；补光/曝光、VST 与文字可读由系统和 App 负责，不把 Editor 视口默认环境隐含作为包的一部分。

## Critic 对照：哪些画面确实看过

- [空井正视](evidence/board-front.png)：空 10×20、柔化外轮廓、暗缝、窄亮边、三段前唇装饰可见，对应 M2 和斜角研究。右侧预留，未画面板。视口地面构图参考线不是导出几何。
- 独立 [D2AssetReview.usda](GraphiteD2/Sources/Scenes/D2AssetReview.usda)（未入包）的 [右斜约 +15°](evidence/tiles-oblique-right.png)、[左斜约 −15°](evidence/tiles-oblique-left.png) 与 [棋子倒角特写](evidence/tiles-bevel-detail.png)：底行两角和右边列保留；可分辨 A2 采纳的宽色面、薄明边、暗侧，以及斜角图中的棋盘厚度。相对研究图/原型，视口下棋子亮面更偏粉彩，但暗井底仍给足识别反差；接触影短而边缘不是参考图意义上的连续柔影。没有把这两个差异说成平台限制。色样只是可看几何与色性的夹具，不是当前棋局、完整反馈或原生截图。
- Builder 尚需验证载入后的材质绑定/方向、统一缩放后的左右留空与裁切、网格与实体叠合、普通/活动/落锁、下一块、虚线落点、消行及失败缘，和实际控制台命中。P/Critic 可用此页关联证据；未改 App、未操作真机或发布、未启动/变更 App Run。

工具记录：根 doctor（shell task `17648`）返回 `PARTIAL`，shell 退出码为 `1`；Editor 6.3.7 的单项诊断、GUI 启动和打包另有成功实证。OpenUSD 环境准备（`1865`）及九个网格的导出（`78610`）均以 `0` 退出。CLI `1.0.0-beta.6 (internal, 15afc29)`，全局和项目插件 beta.6，SDK `no-project`（检查时），知识 `6.2`、模拟器 `6.3.0`（未用）、Editor `6.3.7`、profilingTool `0.3.8`（未用）。未修改插件、SDK 或 Host，无需为本次成果重启会话。OpenUSD 私有导出依赖锁定 26.8。几何核查初次仅因 `Gf.Matrix4d` 没有 `IsIdentity` 方法失败，改用单位矩阵比较后通过。Python 3.9 `zipfile.testzip` 不支持 bundle 压缩方法 93；以系统 `tar` 读实际索引，不把 Python 工具限制当包损坏。
