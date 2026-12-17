# YuTracer

手机版网络模拟器，为《计算机网络基础》课程制作。对标 Cisco Packet Tracer 的
使用方式，在手机上搭拓扑、敲 CLI、跑仿真、做实验。

当前版本：v3.0.3（versionCode 40），包名 `com.yuez.yutracer`，Java 原生，
纯本地仿真引擎，无需联网即可使用核心功能。APK 由作者在 Releases 发布，
仓库只放客户端源码。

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

## 边界（诚实说明）

- 不是 Cisco IOS 的完整复刻，不支持 `.pkt` 文件互通。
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

## 协议

MIT License，见 [LICENSE](LICENSE)。
