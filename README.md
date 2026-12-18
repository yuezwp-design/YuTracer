# YuTracer

手机版网络模拟器，为《计算机网络基础》课程制作。只是模仿 Packet Tracer
的使用方式做教学模拟，在手机上搭拓扑、敲 CLI、跑仿真、做实验。

当前版本：v3.0.5（versionCode 56），包名 `com.yuez.yutracer`，Java 原生，
纯本地仿真引擎，无需联网即可使用核心功能。APK 由作者在 Releases 发布，
仓库只放客户端源码。

## 界面预览

（截图为 v3.0.5 客户端界面。）

| 拓扑画布 | AI 助手 | 物理视图 |
| --- | --- | --- |
| ![拓扑画布](docs/screenshots/04-canvas-v305.svg) | ![AI 助手](docs/screenshots/05-ai-v305.svg) | ![物理视图](docs/screenshots/06-physical-v305.svg) |

| 设置分类 | 课程实验 |
| --- | --- |
| ![设置分类](docs/screenshots/07-settings-v305.svg) | ![课程实验](docs/screenshots/08-labs-v305.svg) |

- **拓扑画布**：路由器/交换机/PC/服务器连线成网，端口标签标在连线两端，
  绿点表示链路通、灰点表示未通（未配 IP、接口未开或线缆类型不对）；
  底部是设备托盘，右下可切换实时/模拟模式。
- **AI 助手**：内置 AI 对话，回复带表格与代码高亮，下方小灰字显示
  步数、tok/s 与上下文用量（含缓存量）；它能通过 MCP 工具直接读拓扑、
  下发配置、验证连通性（见下节）。
- **设置分类**：外观与界面、画布与模拟、AI 供应商与模型、AI 对话、
  扩展与 MCP、权限与工具、数据与项目、关于与诊断八个分类。
- **课程实验**：《计算机网络基础》六个课程作业实验预置拓扑，做完点
  检查结果自动验证；另有十七个章节示例实验。
- **物理视图**：城市 → 大楼 → 配线间/机柜的层级视图，设备按 U 位列出
  型号、IP、接口开启数与 MAC；线缆列表会指出类型错误等未连通原因。

## 下载安装

到本仓库的 **Releases（发行版）** 页面下载最新版 APK 安装即可。
系统要求：Android 5.0 及以上。覆盖安装会保留已有项目与聊天记录。

## 快速上手

1. 打开 App 即是拓扑画布，点底部设备/线缆先选中，再点画布放下。
2. 选中线缆后依次点两台设备，在弹出的端口列表里选接口完成连线，
   绿点表示链路通、灰点表示不通。
3. 双击设备进入配置/CLI，命令模仿 IOS 格式：`enable` →
   `configure terminal` → 配置接口、VLAN、路由等，配置真实影响仿真。
4. 用 PC 的命令提示符 `ping` / `tracert` 验证连通性，不通时会指出断点。
5. 左侧抽屉进入课程实验，选实验后按步骤做，点「检查结果」由引擎判定。
6. AI 助手在抽屉里，先添加供应商并填自己的 API Key，再选模型即可对话，
   也可让它直接操作拓扑排查问题。

## 功能

- **拓扑画布**：路由器 / 交换机 / PC / 笔记本 / 服务器 / 集线器 / 无线路由器 /
  ASA / 云 / AP，型号决定接口；直通线、交叉线、光纤、串口线、Console 线；
  点设备选端口连线，连线端点绿点=通、灰点=不通；缩放、平移、注释、撤销/重做、
  项目保存/打开/导入导出 JSON。
- **设备 CLI**：真实模式切换（用户/特权/全局/接口），命令缩写、Tab 补全、
  `?` 帮助、历史记录；VLAN/trunk/单臂路由、静态路由、RIP、OSPF、EIGRP、
  ACL、NAT、DHCP、HSRP、端口安全、链路聚合等配置真实影响仿真结果。
- **仿真**：ping / traceroute 按配置真实判定，断点定位并给出中文原因；
  简单/复杂 PDU、模拟模式事件列表与分层解析。
- **PC 与服务器**：IP 配置（静态/DHCP）、Windows 风格命令提示符、浏览器、
  邮件、FTP/TFTP、终端；服务器 Web/DNS/DHCP/邮件/FTP/TFTP/AAA 服务真实运行。
- **课程实验**：按《计算机网络基础》六章（计算机网络概述、物理层、数据链路层、
  网络层、运输层、应用层）组织，含课程作业实验（VLAN、静态路由、RIP+OSPF、
  单臂路由等），预置拓扑、步骤与命令、理论自测，检查结果由引擎真实判定。
- **指令手册**：内置 IOS 路由/交换、PC 命令与排障指令手册，可搜索、复制。
- **AI 助手**：可配置 OpenAI 兼容供应商/模型，流式回复、思考过程折叠、
  工具调用可直接操作拓扑与排查问题；权限分只读/询问用户/完全权限。
  API Key 只保存在本机。
- 全中文界面，浅色/深色整 App 切换，所有终端真交互输入（无底部输入框）。

## 内置 AI 与 MCP 工具

App 内置 AI 助手（抽屉进入）：自行添加 OpenAI 兼容供应商、填 API Key、
勾选模型即可对话，Key 只存本机。流式回复、思考过程折叠展开、工具调用
就地折叠、聊天实时保存、多会话与收藏、联网搜索、用量统计（步数 ·
tok/s · 上下文总量（已缓存量），取自供应商 usage）。

AI 通过内置的 **62 个 MCP 工具**直接操作模拟器，不只是口头回答。
权限分只读 / 询问用户 / 完全权限，写操作默认要你确认，工具结果会
如实报告是否真正生效。工具按用途分：

- **读状态**：`get_topology`、`get_device_config`、`list_interfaces`、
  `get_routing_table`、`get_ospf_neighbors`、`get_services`、`list_commands`
- **搭拓扑**：`build_topology`（一次建好整网）、`add_device`、`add_link`、
  `auto_layout`、`move_device`、`rename_device`、`copy_device`、注释与撤销/重做
- **下配置**：`run_cli`（在设备上逐行执行 CLI）、`set_interface`、
  `set_pc_ip`、`set_pc_dhcp`、`pc_cmd`、`server_service`
- **验证排障**：`ping_test`、`traceroute_test`、`verify_routing`、
  `verify_vlan`、`ping_matrix`、`verify_all`、`check_goal`、`subnet_calc`
- **实验与项目**：`list_labs`、`open_lab`、`check_lab`、项目打开/保存/
  导入导出、快照创建/恢复、`get_config_diff`
- **仿真与其它**：`send_pdu`、`sim_step`、`sim_run`、`screenshot_topology`、
  `web_search`、设置读写、页面跳转

典型用法：让它「搭一个三路由器加 VLAN 的拓扑并配通」，它会先建拓扑、
排版、下发 CLI 配置，最后 ping 验证并汇报结果；或把实验报错发给它，
它读当前拓扑与配置定位断点再修。

## 边界（诚实说明）

- 教学模拟，非思科官方产品；CLI 只是模仿 IOS 命令格式，不是完整复刻，
  不支持 `.pkt` 文件互通。
- BGP / IS-IS 未实现，CLI 会明确提示不支持。
- `ping -t` 为模拟输出，非真正无限 ping。
- AI 图片视觉未真正发送到模型，截图为附件加文字说明。

## 从源码构建

需要 JDK 17 与 Android SDK（build-tools 36.0.0、platform android-36）：

```bash
./build.sh
```

产物在 `out/YuTracer-v<版本>.apk`。首次构建会在本地生成签名 keystore
（已被 `.gitignore` 排除，不要提交）。SDK 不在 `~/Android/Sdk` 时设置
`ANDROID_HOME`。

## 作者

yue · 官方群 565310763

## 引用与说明

- 使用方式与界面布局模仿 Cisco Packet Tracer，设备图标为手绘的同类风格
  矢量图，未使用思科的任何图片、素材或代码；Cisco、Packet Tracer、IOS
  为思科的商标，本项目与思科无任何关系，非官方产品。
- CLI 命令与输出格式模仿 Cisco IOS 的公开用法（命令名、模式、show 表格
  样式），引擎为独立实现的教学模拟，不是 IOS 复刻。
- 实验章节顺序与部分作业题型来自《计算机网络基础》课程内容。
- AI 助手界面风格与作者的另一个项目 YuPy 保持一致；接口按 OpenAI 兼容
  API 格式对接，供应商与密钥由用户自行配置。
- AI 联网搜索调用 DuckDuckGo / 搜狗 / 必应的公开搜索页面；关于页头像
  通过腾讯 QQ 头像服务（qlogo.cn）按 QQ 号拉取并本地缓存。
- 无第三方代码库依赖：纯 Java + Android SDK 系统 API，Markdown 渲染、
  JSON 解析、仿真引擎均为本项目自有实现。

## 协议

MIT License，见 [LICENSE](LICENSE)。
