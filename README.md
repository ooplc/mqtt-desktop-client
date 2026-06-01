# Windows MQTT 客户端

这是一个基于 Java Swing 的 Windows 桌面 MQTT 客户端，界面布局参考示例图，内置 MQTT 3.1.1 协议实现，不依赖第三方库。

## 功能

- 连接/断开 MQTT 服务器
- 用户名、密码、客户端 ID 登录
- 主题订阅
- 消息发布
- QoS 0/1/2
- 接收消息显示
- 运行日志显示
- 心跳包
- 域名解析

## 运行

双击 `run.bat`。首次运行会自动编译并生成 `mqtt-client.jar`。

也可以在命令行中执行：

```bat
build.bat
java -jar mqtt-client.jar
```

## 生成 Windows 应用目录

执行：

```bat
package.bat
```

成功后会生成：

```text
dist\MqttClient\MqttClient.exe
```

该目录包含运行所需的 Java Runtime，可以直接复制到其他 Windows 机器上使用。

## 环境要求

- Windows
- JDK 17 或更高版本

当前工程已经按 JDK 17 验证编译。
