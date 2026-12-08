# 对立酱

对立酱是 Spigot 26.2 和 26.3 的食物插件。一个普通水瓶、一个熟牛排和一个熟鸡肉可以在 2×2 或 3×3 网格中任意排列，合成一瓶对立酱。吃掉一瓶增加 12 点饥饿值和 14.4 点饱和度，分别相当于蘑菇煲的两倍，仍受原版当前饥饿值与饱和度上限约束。生存模式完整食用后，空玻璃瓶由 Minecraft 返还一次。

插件采用 [GAL 开发示例](https://github.com/tomh500/MCQQBridge) 的分工。Bukkit 管合成和食用规则，资源包管外观。此物品走原版物品、合成与资源包协议，装有三种 Master 的 Java 客户端、原版 Java 和经 Geyser 登录的基岩端都能使用同一套服务端规则。

## 构建

在安装 JDK 25 和 Python 3 的 Windows 开发环境中运行 `./build.ps1`。默认使用本地 Maven 缓存里的 Spigot 26.2 shaded API，可用 `-SpigotApi` 指向其他 API JAR。唯一贴图源为 `packs/duili_sauce.png`，两个客户端资源包共用同一张图。

| 文件 | 位置或用途 |
| --- | --- |
| `dist/DuiliSauce-0.1.1.jar` | 允许合成和使用的 Spigot 后端 `plugins/` |
| `dist/DuiliSauce-0.1.0-java.zip` | Java 客户端可直接访问的 HTTP(S) 静态 URL |
| `dist/duili-sauce.json` | Bungee 上的 `plugins/Geyser-BungeeCord/custom_mappings/` |
| `dist/duili-sauce.mcpack` | Bungee 上的 `plugins/Geyser-BungeeCord/packs/` |
| `dist/SHA256SUMS.txt` | 安装前核对产物 |

## Java 资源包

将 ZIP 原样发布到 Java 客户端能访问的固定 URL，例如 `https://example.test/packs/DuiliSauce-0.1.0-java.zip`。在各目标后端的 `plugins/DuiliSauce/config.yml` 设置地址，再重启对应后端。

```yaml
resource-pack:
  url: 'https://example.test/packs/DuiliSauce-0.1.0-java.zip'
  required: true
```

Java 资源包 SHA-1 随 JAR 打包，服务器在玩家加入时用固定 UUID 推送同一份包。调整贴图后重新构建插件和资源包，并为新包使用新的 URL。默认配置的空 URL 会保留合成和食用能力，玩家使用基础物品外观。

## Geyser 资源包

把两个基岩版文件放入上表目录，确保 `gameplay.enable-custom-content: true`。需要玩家必装时，启用 `gameplay.force-resource-packs: true`，然后正常重启代理。Geyser 按 Java 的 `duilisauce:duili_sauce` 物品模型映射到同名基岩版物品，把饥饿值和饱和度映射成基岩版食物组件。吃完后的玻璃瓶以 Java 服务端同步的背包为准。

现有 Geyser-BungeeCord b1281 会为基岩玩家自动确认必需的 Java 资源包，基岩玩家只接收 Geyser 下发的基岩包。 [Geyser 实现](https://github.com/GeyserMC/Geyser/blob/b9d535a67cb6ef75a38140db0bd5ac2ccbe1e9ba/core/src/main/java/org/geysermc/geyser/translator/protocol/java/JavaClientboundResourcePackPushPacket.java) · [自定义物品映射](https://geysermc.org/wiki/geyser/custom-items/)

## 事件和兼容性

- `PlayerJoinEvent` 让玩家发现配方并请求 Java 包。
- `PrepareItemCraftEvent` 清除非法预览。服务端的无序合成匹配可按药水材料匹配，所以 `CraftItemEvent` 在普通点击和批量合成时重新核验药水确为水。喷溅水瓶、空瓶、其他药水及带额外药水效果的水瓶都无法合成。
- `CrafterCraftEvent` 给红石合成器应用相同的检查。
- 饥饿、饱和和空瓶使用原版物品组件。插件无需手动处理进食事件或往背包再发一瓶。
- 保留命名空间和模型 ID。更新支持的后台时只替换插件和资源文件，已有物品继续按相同的 ID 显示。

## 玩家命令

- `/duilisauce recipe` 显示材料并解锁工作台的原版配方书条目。
- `/duilisauce book` 领取绑定该配方的原版知识之书。
- `/duilisauce give` 领取一份成品。此命令默认仅对管理员开放，也可以授予 `duilisauce.give` 权限。
