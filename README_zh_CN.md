# 沉浸式飞机 · 鼠标飞行分支（1.21.1）

**Immersive Aircraft**（作者 Luke100000）的非官方分支，为原有的固定翼飞机加上战争雷霆式鼠标飞行，
并附带机载飞控 HUD 与加力（WEP）。

全部功能**默认关闭**，不开启时与原版行为完全一致。

---

## 环境

| | |
|---|---|
| Minecraft | 1.21.1 |
| Java | 21 |
| Fabric | Loader 0.18.1+，Fabric API 0.104.0+ |
| NeoForge | 21.1.x |
| Cloth Config | 15.x（可选，只有游戏内配置界面需要） |

---

## 分支新增功能

### 1. 鼠标飞行（仅固定翼飞机）

移动鼠标，飞机朝准星飞。鼠标只转动一个**世界空间的准星**，机身与相机各自独立追它，所以机身转速与
"准星偏离机头多少"成正比，而不是直接跳到准星上。

- **键盘照常可用**，而且是叠加关系不是互斥：A/D、W/S 适合精细配平，还能压过鼠标。
- **第三人称**地平线保持水平、机身恒在画面中心；准星与机头的偏差被画成 **CCIP 标记**，
  也就是机炮指向。
- **第一人称**相机锁机头，按住**左 Alt** 环顾。
- 俯仰不做限位，可以完成筋斗。

在配置里打开 `mouseFlightControl` 启用。

### 2. 拟战争雷霆飞控 HUD

左上角显示油门、速度、海拔、相对高度，使用等宽 HUD 字体。打开 `showWtFlightHud` 启用。

### 3. 加力（WEP）

油门上限 110%。超过 100% 时读数旁出现 `WEP` 标签并开始计时，用尽后油门回落 100% 并进入冷却。
时长与冷却可配置。

### 4. 更细的油门

键盘油门步长从 0.1 改为 0.025，油门杆才调得动。

### 5. NeoForge 端配置界面

上游只做了 Fabric 的 ModMenu 集成，本分支补上了 NeoForge 的配置界面入口。两端都可以用 `]` 打开。

---

## 与上游原版 IA 的关系

这是 Immersive Aircraft（GPL-3.0-only）的**衍生作品**。具体来说：

- **modid 未改**（`immersive_aircraft`），所以**附属载具模组照常可用**，但本分支**不能与原版共存** ——
  它会替换原版。
- 所有改动都是**增量**。原版的键盘操控路径未动；鼠标飞行是一条独立分支，只对 `AirplaneEntity`
  的子类、只在空中、且只在配置开启时生效。
- 直接继承 `VehicleEntity` / `AircraftEntity` 的附属载具**不受影响**（`supportsMouseControl()`
  默认 false）。
- 继承 `AirplaneEntity` 但覆写了 `updateController()` 且没调 `super` 的载具会被识别出来
  （`isMouseControlLive()`），相机与键盘自动退回原版行为。

**上游自带的鼠标转向被替换了。** 1.21.1 上游有一个用反引号切换的简易实现，两者不能共存 ——
都想接管偏航/俯仰输入。本分支复用了上游的 `freeLook` 按键，移除了 `mouseControl`。

英文改动记录见 [docs/CHANGELOG.md](docs/CHANGELOG.md)。1.20.1 分支的仓库里另有一份更长的中文技术档案，
记录了调参过程。

## 设计参考

未从这两个项目复制任何代码，仅作架构参考。

- **卓越前线（Superb Warfare）** —— 服务端权威的载具模组，用四元数表达机身姿态。参考它如何把
  权威姿态与相机解耦。
- **[MouseFlightUnity](https://github.com/brihernandez/MouseFlight)**（MIT，© 2018 Brian Hernandez）——
  战争雷霆式相机架从这里来：一个由鼠标直接旋转的瞄准变换、一个阻尼看向它的相机架、以及朝同一
  瞄准点飞的飞机。两张准星贴图也来自该项目。

## 第三方资源

| 资源 | 来源 | 许可 |
|---|---|---|
| `textures/gui/ccip.png` | MouseFlightUnity（`Assets/MouseFlight/Demo/UI/Crosshair.png`） | MIT，© 2018 Brian Hernandez |
| `textures/gui/mouse_crosshair.png` | MouseFlightUnity（`MouseCrosshair.png`） | MIT，© 2018 Brian Hernandez |
| `font/wt_hud.ttf` | JetBrains Mono NL Regular | SIL OFL 1.1，© 2020 The JetBrains Mono Project Authors |

许可全文：`LICENSE`（GPL-3.0）、`assets/immersive_aircraft/font/OFL.txt`（OFL）。

## 构建

```bash
export JAVA_HOME=/path/to/jdk21
./gradlew build
```

产物：

- `fabric/build/libs/immersive_aircraft-fabric-1.21.1-MouseFlight.jar`
- `neoforge/build/libs/immersive_aircraft-neoforge-1.21.1-MouseFlight.jar`

版本号取自 `HEAD` 上的 git tag；没有 tag 时回落为 `1.21.1-SNAPSHOT`。

## 许可

GPL-3.0-only，与上游一致。见 `LICENSE` 与 `NOTICE.txt`。
