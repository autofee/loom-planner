# Loom 项目设计文档

> 依据对话 <https://qianwen.my.cn/share/chat/eae225a438764fb18f30792c5453e9cc?lang=zh-CN> 整理，并按最终架构收敛。

Loom 是一个面向 Java / Spring Boot 的轻量级 Agent 编排内核。它把“计划”和“执行”彻底分开：

```text
计划层：Plan 树，只描述目标如何被拆解、切换、回退
执行层：Propeller + Tool，只描述一个确定动作如何被工具执行
```

---

## 1. 设计目标

传统图编排框架把节点、边、条件、重试、熔断、平替都混在一张图里。Loom 的目标是把这些职责拆开：

- `Plan` 只负责计划结构和计划层操作；
- `Propeller` 是一个确定动作的执行端点；
- `Tool` 是有限的执行工具，失败可切换，但不会继续细化；
- `Blocker` 分为计划层和执行层，不互相污染；
- `Planner` 只生成一个可运行的计划树，不参与工具执行。

---

## 2. 核心模型

### 2.1 Plan 只有两种状态

```java
public enum PlanKind {
    UNDETERMINED,
    DETERMINED
}
```

#### UNDETERMINED：未确定计划

- 不包含 `Propeller`
- 持有两种子计划结构：
  - `pendingPlans: List<Plan<C>>`：N 选 1 的候选计划
  - `subPlans: List<Plan<C>>`：确定性组合子计划，表达 `A = a1 + a2 + a3`
- 可以细化、平替、重置、停止、回退
- 间接包含多个可执行动作

```text
UNDETERMINED Plan
├── composition = ALTERNATIVE | SEQUENCE
├── pendingPlans   # N 选 1
│   ├── DETERMINED Plan → Propeller A → tools
│   └── DETERMINED Plan → Propeller B → tools
├── subPlans       # 确定性组合，顺序执行
│   ├── a1
│   ├── a2
│   └── a3
└── parentPlan
```

计划层所有操作本质上都是对 `pendingPlans`、`subPlans` 和 `parentPlan` 的操作：

| 操作 | 本质 |
|---|---|
| 细化 | 向 `subPlans` 或 `pendingPlans` 增加子计划 |
| 确定组合 | 设置 `composition = SEQUENCE`，用 `subPlans` 表达必经子目标 |
| 平替 | 切换到 `pendingPlans` 中另一个计划 |
| 停止 | 移除或终止当前计划 |
| 重置 | 重新生成 `subPlans` / `pendingPlans` |
| 回退 | 通过埋点回到指定层次的计划 |

#### DETERMINED：已确定计划

- 只包含一个 `Propeller`
- `pendingPlans` 为空
- 是可运行的最小计划单元

```text
DETERMINED Plan
└── Propeller
    └── pendingTools
```

### 2.2 PlanCandidate 已删除

旧模型中的 `PlanCandidate` 已被 `Plan` 替代。

| 旧字段 | 新归属 |
|---|---|
| `id` | `Plan.id` |
| `strategyName` | `Plan.name` |
| `confidence` | `Plan.confidence` |
| `estimatedCost` | `Plan.estimatedCost` |
| `tasks` | 由子 `Plan` 树间接表达 |

现在不再有：

```text
PlanCandidate.tasks = List<Propeller>
```

### 2.3 Propeller 与 Tool

`Propeller` 是确定计划的执行端点：

```java
public interface Propeller<C> extends Progressor {
    String goal();
    default String entity() { return name(); }
    default String input() { return "context"; }
    default String output() { return goal(); }
    Set<String> tags();
    List<Tool<C>> pendingTools();
    Map<String, Object> buildToolParams(C context);
    float progressWeight();
    float deviationCost();
}
```

`PropellerBuilder` 才是工具箱；`Propeller` 是该工具箱构建出的执行端点。  
两者都使用 `entity / input / output` 三元素描述：

| 元素 | `PropellerBuilder` 含义 | `Propeller` 含义 |
|---|---|---|
| 操作实体 `entity` | 工具箱操作的业务实体 | 本次执行操作的业务实体 |
| 输入 `input` | `Plan` | 上下文参数 |
| 输出 `output` | `Propeller` | 执行结果目标 |

`Tool` 也具备同样的三元素：

```java
public interface Tool<C> extends Progressor {
    default String entity() { return name(); }
    default String input() { return "params"; }
    default String output() { return name(); }
    Set<String> tags();
    Set<String> capabilities();
    ToolInteractionMode interactionMode();
    ToolResult execute(C context, Map<String, Object> params);
}
```

工具天然有两个边界：

1. 数量有限；
2. 不能继续细化成子工具。

所以工具层不会无限递归，失败后只会：

```text
重试当前工具 → 切换下一个工具 → 工具耗尽后失败
```

### 2.4 PlanTemplate：策略级信息源

`PlanTemplate` 放在 `api` 包，结构类似 `PropellerBuilder`：

```java
public interface PlanTemplate<C> extends Progressor {
    boolean matches(Plan<C> plan);
    Plan<C> build(Plan<C> plan, ToolRegistry<C> toolRegistry);
}
```

它不是模板数据容器，而是“可转化为计划树一部分的信息源”，用于减少 LLM 调用次数。  
它有两种形态：

1. 生成一棵计划树片段：`PlanComposition.SEQUENCE + subPlans`
2. 直接生成末端任务：`Plan.determined(...)`，其中带一个 `Propeller`

当前内置 `DefaultPlanTemplate.swot()`：

```text
分析产品竞争力
├── 优势分析
├── 劣势分析
├── 机会分析
└── 威胁分析
```

默认实现 `DefaultPlanTemplate` 支持：

```java
template.withSequenceChild(DefaultPlanTemplate.Node.of("补充分析"));
template.withoutSequenceChild("威胁分析");
template.withAlternative(DefaultPlanTemplate.Node.of("简版竞争力分析"));
template.withKeyword("竞品分析");
template.withTerminalPropeller(propeller);
```

`PlanTemplateRegistry<C>` 由 `RuleBasedPlanner` / `HoldbackRulePlanner` 持有：

- `register(template)`
- `findMatching(plan)`
- `all()`

细化时流程：

```text
PlanRuntime 调用 Planner.expand
  → Planner 先查 PlanTemplateRegistry
  → 命中：template.build(...) 快速生成子计划
  → 未命中：常规 PropellerBuilder/ToolRegistry 细化
  → 模板计划失败：回退常规细化；若模板已初始化 pendingPlans，则重置计划
```

### 2.5 PropellerBuilder 工具箱 Provider

`PropellerBuilder` 是工具箱，`PropellerBuilderProvider` 用于集中提供一组工具箱：

```java
public interface PropellerBuilderProvider<C> extends Progressor {
    List<PropellerBuilder<C>> getBuilders();
}
```

`PropellerBuilderProviderRegistry<C>` 负责收集 Provider，并把其中的 Builder 注册到 `PropellerBuilderRegistry`。

### 2.6 Propeller 的来源：Builder + ToolRegistry + Factory

`Propeller` 保持为可执行单元，并与工具保持连接。  
变化在于：Spring 不再直接注册 `Propeller`，而是注册：

- `Tool`：执行工具，进入 `ToolRegistry`
- `PropellerBuilder`：工具箱，进入 `PropellerBuilderRegistry`
- `PropellerBuilderProvider`：一组工具箱的提供者，进入 `PropellerBuilderProviderRegistry`

核心入口是：

```text
PropellerFactory.generateByPlan(Plan p)
```

逻辑：

```text
1. 遍历 PropellerBuilderRegistry 中的 builder
2. 找第一个 builder.matches(plan) 为 true 的 builder
3. 若找到，用 builder.build(plan, toolRegistry) 构建 Propeller
4. 若没有合适 builder，调用 ToolRegistry.resolve(plan) 按 tag/name/capability/@工具名 显式筛选工具
5. 若得到工具，构建默认 Propeller
6. 若仍无工具，则不可构建，Plan 需要向下细化
```

返回值为 `PropellerBuildResult`，区分：

```text
buildable / propeller / source / reason
```

`Propeller` 支持两种工具执行模式：

| 模式 | 说明 |
|---|---|
| `FIRST_SUCCESS` | 任一工具成功即结束，适合候选工具平替 |
| `SEQUENCE` | 按工具序列依次执行，适合工具箱工作流 |

loom 已内置一批基础工具与工具箱 Builder，详见：`docs/基础工具清单.md`。

### 2.7 GraphDefinition：可沉淀的复合资产

`GraphDefinition` 位于 `loom-graph`，是 DAG / 状态图资产的统一描述：

```text
GraphDefinition
├── id / name / version / source
├── entity / input / output
├── goalPatterns
├── nodes: List<Node>
├── edges: List<Edge>
└── topologicalOrder() / validate()
```

它不是 Planner，也不是 Agent，而是一份可验证、可版本化、可复用的图资产。  
同一个 `GraphDefinition` 有两种投影：

| 投影 | 类型 | 输出 | 归属层 |
|---|---|---|---|
| 执行投影 | `GraphTool` | `ToolResult` | 执行层 |
| 规划投影 | `GraphPlanTemplate` | `Plan` / plan subtree | 规划层 |

#### 执行投影：GraphTool

```text
Plan → Propeller → GraphTool → 多个子 Tool
```

对计划层来说，`GraphTool` 是一个普通工具；对执行层来说，它内部是一张 DAG。  
GraphTool 按 `GraphDefinition.topologicalOrder()` 执行节点，聚合 stateUpdates、输出和成本。

#### 规划投影：GraphPlanTemplate

`GraphPlanTemplate` 实现 `PlanTemplate`：

```java
boolean matches(Plan<C> plan);
Plan<C> build(Plan<C> plan, ToolRegistry<C> toolRegistry);
```

支持两种模式：

| 模式 | 行为 |
|---|---|
| `PLAN_SUBTREE` | 把图展开为 `subPlans`，每个节点成为一个子计划 |
| `COMPOSITE_TOOL` | 生成一个末端 `Plan`，其中 Propeller 只持有 `GraphTool` |

#### 沉淀闭环

```text
开放问题
→ Forward Planning
→ Trace
→ LLM 提炼执行轨迹
→ GraphDefinition 候选
→ 人工验证 / 修改
→ 注册为 GraphTool + GraphPlanTemplate
→ 下次粗粒度匹配
→ 减少 LLM 调用
```

这就是 Loom 的“越用越有沉淀”机制：  
第一次靠探索，第二次靠模板，第三次靠复合工具。

---

## 3. 模块结构

项目使用 Gradle 8.10.2 多模块构建：

```text
loom/
├── settings.gradle
├── build.gradle
├── gradle.properties
├── gradlew / gradlew.bat
├── loom-graph/
│   └── io.github.loom.graph
│       ├── api        StateMachine, Node, Edge, CheckpointStore
│       ├── model      NodeOutcome, StepRequest, StepResult, RunResult, Checkpoint, GraphDefinition
│       ├── core       StateGraph
│       ├── store      InMemoryCheckpointStore
│       └── exception  GraphException
├── loom-planner-sdk/
│   └── io.github.loom.planner.sdk
│       ├── api        Planner, Propeller, PropellerBuilder, PropellerBuilderProvider, PropellerBuilderProviderRegistry, PlanTemplate, PlanTemplateRegistry, Tool, ToolProvider, ToolRegistry, HumanInteractionGateway, PlanBlocker, ToolBlocker, LoomEngine
│       ├── model      Plan, PlanKind, PlanComposition, PlanRequest, Metrics, ToolResult, ToolEvent, ToolInteractionMode, PropellerBuildResult
│       ├── decision   PlanDecision, PlanBlockerDecision, ToolBlockerDecision
│       └── exception  LoomException
├── loom-planner-core/
│   └── io.github.loom.planner.core
│       ├── config         LoomProperties
│       ├── engine         DefaultLoomEngine, PlanRuntime, ExecutionRuntime
│       ├── planner        AbstractPlanner, MainPlanner, QuickRulePlanner, HoldbackRulePlanner, RuleBasedPlanner, LLMBasePlanner, DefaultPlanTemplate, GraphPlanTemplate
│       ├── llm            LLMClient, OpenAiCompatibleLLMClient, LLMPromptLoader, LLMToolRegistry, LLMPlanService, LLMBuilderService, LLMTemplateService, LLMToolService
│       ├── blocker        Plan*Blocker, Tool*Blocker
│       ├── tool           GraphTool, ToolLLMToolAdapter
│       ├── support        DefaultToolRegistry, DefaultToolProviderRegistry, PropellerBuilderRegistry, PropellerFactory, Scorer, TopKSelector, BlockerChain
│       └── autoconfigure  LoomAutoConfiguration
└── loom-demo/
    └── io.github.loom.demo
        ├── app     LoomDemoApplication
        ├── config  DemoConfiguration
        └── web     LoomController, ComponentController, PageController, ComponentCatalog, RunRequest, RunResponse
```

依赖方向：

```text
loom-demo → loom-planner-core → loom-planner-sdk → loom-graph
```

---

## 4. Planner 的职责

`Planner` 只负责计划层：

```java
public interface Planner<C> {
    Plan<C> plan(PlanRequest request, C context);
    List<Plan<C>> expand(Plan<C> plan, int count);
    PlanDecision<C> decide(Plan<C> plan, StepResult lastResult, C context, Metrics metrics);
}
```

### 4.1 plan

生成一个 `UNDETERMINED` 根计划，并把候选执行方案变成子 `Plan`。

### 4.2 expand

为一个 `UNDETERMINED` 计划生成 `pendingPlans`。

### 4.3 initializePendingPlans

支持按层次和数量初始化：

```yaml
loom:
  planner:
    pending-plan-init-depth: 0
    pending-plan-init-count: 2
```

语义：

| depth | 行为 |
|---:|---|
| 0 | 不初始化；运行时需要时再初始化 |
| 1 | 只初始化当前层候选计划 |
| 2 | 当前层每个候选计划再初始化指定数量子计划 |
| 3 | 继续递归一层 |

### 4.4 decide

只做计划层决策：

```text
NONE / EXPAND / SWITCH_PLAN / RESET_PLAN / STOP_PLAN / ROLLBACK
```

`Propeller` 不再通过 `needs_refinement` 标签触发细化。

### 4.5 AbstractPlanner、RuleBasedPlanner 与 MainPlanner

`AbstractPlanner<C>` 抽取所有 Planner 共用逻辑：

- 根计划创建；
- 模板优先展开；
- 常规 Builder / ToolRegistry 展开；
- 失败后的切换、重置、回退；
- 模板失败后的回退。

`RuleBasedPlanner<C>` 继承 `AbstractPlanner<C>`，保持无 LLM 依赖路径。它细化为：

- `QuickRulePlanner<C>`：快速规则路径。根计划无 `parentPlan` 时固定展开为六步：补齐上下文、提取补充意图、设定思维认知（可通过 `loom.skipCognitionSetup` 跳过）、分析拆解意图、制定整体计划、编写总结汇报；非根计划不处理，交给后续阶段。
- `HoldbackRulePlanner<C>`：兜底规则路径，保留模板 + 常规 Builder / ToolRegistry 展开。

`LLMBasePlanner` 继承 `AbstractPlanner<Map<String, Object>>`，并引入：

```text
LLMPlanService
  └── LLMClient
       ├── LLMPromptLoader → llm.yml 系统提示词
       └── LLMToolRegistry → 可被模型调用的工具定义
```

职责边界：

- `LLMBasePlanner` 不是驱动器，仍然被 Engine 调用；
- LLM 只在 `expand` 和失败后的 `decide` 边界被调用；
- LLM 输出必须转成 `Plan` 片段或 `PlanDecision`；
- `expandByLlm` / `decideByLlm` 只返回 LLM 结果，不夹带规则回退，供 `MainPlanner` 编排。

`MainPlanner` 实现 `Planner<Map<String, Object>>`，内嵌三段规划器：

```text
QuickRulePlanner → LLMBasePlanner → HoldbackRulePlanner
```

第一段负责快速展开，第二段在快速规则无法处理时给出保守计划，第三段在 LLM 不可用、返回空结果或决策失败时兜底。

默认自动装配会把 `Planner` Bean 切换为 `MainPlanner`。  
当 `llm-enabled=false` 或未配置 API Key 时，第二段自动跳过，由第三段规则兜底。

计划驱动、意图降级、BootPlan 与分阶段实现方案详见：`docs/计划驱动与意图驱动设计.md`。

---

## 5. 运行时分层

### 5.1 PlanRuntime

负责：

- 遍历 `Plan` 树
- 对 `UNDETERMINED` 调用 `PropellerFactory.generateByPlan(plan)`
  - 构建成功：`plan.determine(propeller)` 后进入执行
  - 构建失败：细化 `pendingPlans`
- `DETERMINED` 执行失败后，允许二次构建；失败仍存在则重新规划/细化
- 计划层 Blocker 检查
- 埋点记录与回退
- 计划结果汇总

```mermaid
flowchart TB
    A[execute Plan] --> B{Plan.kind}
    B -- UNDETERMINED --> G[PropellerFactory.generateByPlan]
    G -- buildable --> H[plan.determine]
    H --> E[ExecutionRuntime]
    G -- not buildable --> C[PlanBlockerChain + pendingPlans]
    C --> A
    B -- DETERMINED --> E
    E -- tool failed --> G
    E -- success --> F[RunResult]
```

### 5.2 ExecutionRuntime

负责：

- 读取 `Propeller.pendingTools()`
- 按优先级选择工具
- 根据 `ToolInteractionMode` 分流：
  - `AUTO`：直接执行
  - `HUMAN_APPROVAL`：人工授权后执行
  - `HUMAN_INPUT`：人工补充参数/答案后执行
- 触发工具事件
- 工具层 Blocker 检查
- 重试 / 平替 / 终止工具
- 汇总为 `StepResult`

```mermaid
flowchart TB
    A[Propeller] --> B[pendingTools]
    B --> C[Tool.execute]
    C --> D[ToolEvent]
    D --> E[ToolBlockerChain]
    E -- RETRY_TOOL --> C
    E -- FALLBACK_TOOL --> B
    E -- HALT_TOOL --> F[Propeller failed]
    E -- CONTINUE --> G[Propeller success]
```

---

## 6. Blocker 分层

### 6.1 计划层 Blocker

接口：

```java
PlanBlockerDecision check(C context, PlanBlockerSnapshot<C> snapshot);
```

动作：

```text
CONTINUE / SWITCH_PLAN / RESET_PLAN / STOP_PLAN / ROLLBACK / COMPLETE_WITH_DEVIATION / HALT_SYSTEM
```

默认实现：

| 实现 | 作用 |
|---|---|
| `PlanResourceGuard` | 成本预算熔断 |
| `PlanTimeoutBlocker` | 超时熔断 |
| `PlanConfidenceGuard` | 子计划可信度过低时停止 |
| `PlanErrorLimitBlocker` | 失败次数过多时重置计划 |
| `PlanSemanticLoopBlocker` | 重复输出时停止计划 |

### 6.2 工具层 Blocker

接口：

```java
ToolBlockerDecision check(C context, ToolBlockerSnapshot<C> snapshot, ToolEvent event);
```

工具事件：

```text
TOOL_SELECTED / TOOL_STARTED / TOOL_SUCCEEDED / TOOL_FAILED / TOOL_SKIPPED / TOOL_EXHAUSTED / PROPELLER_COMPLETED
```

动作：

```text
CONTINUE / SKIP_TOOL / RETRY_TOOL / FALLBACK_TOOL / HALT_TOOL
```

默认实现：

| 实现 | 作用 |
|---|---|
| `ToolRetryBlocker` | 工具失败后重试 |
| `ToolFallbackBlocker` | 重试耗尽后切换工具 |
| `ToolHaltBlocker` | 工具耗尽后终止推进器 |

---

## 7. 埋点与回退

`Plan` 记录：

```java
PlanAnchor(String id, String planId, int depth, int currentIndex, Instant createdAt)
```

API：

```java
loom.markAnchor(runId, anchorId);
loom.rollbackToAnchor(runId, anchorId);
```

回退时：

1. 从当前计划沿 `parentPlan` 查找埋点；
2. 找到目标 `planId`；
3. 恢复目标计划的 `currentIndex`；
4. 从该位置继续执行。

Demo HTTP 接口：

| 方法 | 路径 | 说明 |
|---|---|---|
| `POST` | `/api/loom/anchor/{runId}` | 埋点 |
| `POST` | `/api/loom/rollback/{runId}` | 回退并继续 |

---

## 8. Spring Boot 集成

引入：

```groovy
dependencies {
    implementation 'io.github.loom:loom-planner-core:0.1.0-SNAPSHOT'
}
```

自动装配 Bean：

- `ToolRegistry`
- `ToolProviderRegistry`（默认实现 `DefaultToolProviderRegistry`）
- `PropellerBuilderRegistry`
- `PropellerFactory`
- `HumanInteractionGateway`
- `Planner`
- `PlanBlockerChain`
- `ToolBlockerChain`
- `CheckpointStore`
- `LoomEngine`
- `LoomTemplate`

常用配置：

```yaml
loom:
  planner:
    max-depth: 5
    top-k: 3
    min-candidate-confidence: 0.35
    deviation-tolerance: 0.6
    max-cost: 100.0
    max-elapsed-ms: 300000
    max-failure-count: 5
    pending-plan-init-depth: 0
    pending-plan-init-count: 2
    tool-max-attempts: 3
    max-build-attempts: 2
    checkpoint-enabled: true
    llm-enabled: ${LLM_ENABLED:false}
    llm-api-key: ${LLM_API_KEY:}
    llm-base-url: '${LLM_BASE_URL:https://api.openai.com/v1}'
    llm-model: ${LLM_MODEL:gpt-4o-mini}
    llm-timeout-ms: 30000
    llm-temperature: 0.2
    llm-max-tokens: 4096
    llm-config: classpath:llm.yml
```

`llm.yml` 通过 `llm.prompts.<service>.system` 提供系统提示词：

```yaml
llm:
  prompts:
    plan:
      system: ...
    builder:
      system: ...
    template:
      system: ...
    tool:
      system: ...
```

---

## 9. 构建与运行

```bash
./gradlew build
./gradlew :loom-demo:bootRun
./gradlew publishToMavenLocal
```

Windows 使用 `gradlew.bat`。

Demo 接口：

| 方法 | 路径 | 说明 |
|---|---|---|
| `GET` | `/api/loom/health` | 健康检查 |
| `GET` | `/api/loom/presets` | 示例目标 |
| `GET` | `/api/loom/planners` | 可选 Planner 列表 |
| `GET` | `/api/loom/llm/status` | LLM 启用状态、Key 是否存在、最近调用结果 |
| `POST` | `/api/loom/run` | 执行计划，请求体可带 `planner=mainPlanner|quickRulePlanner|ruleBasedPlanner|llmBasePlanner|holdbackRulePlanner` |
| `POST` | `/api/loom/anchor/{runId}` | 埋点 |
| `POST` | `/api/loom/rollback/{runId}` | 回退继续 |
| `GET` | `/api/loom/components` | 查看 Tool / PropellerBuilder / PlanTemplate / GraphDefinition 等组件 |
| `GET` | `/` | Thymeleaf 执行页面，支持选择规则 Planner 或 LLM Planner |
| `GET` | `/components` | Thymeleaf 组件总览 |
| `GET` | `/components/tools` | Tool 表格页 |
| `GET` | `/components/builders` | PropellerBuilder 表格页 |
| `GET` | `/components/providers` | PropellerBuilderProvider 表格页 |
| `GET` | `/components/templates` | PlanTemplate 表格页 |
| `GET` | `/components/graphs` | GraphDefinition 表格页 |

`POST /api/loom/run` 响应现在包含：

```text
runId / planner / completion / deviation / cost / terminalReason / output
traceSize / planTree / trace / reportValidation / contextEntries / intents
```

`planTree` 展示根计划、候选子计划、确定性子计划、末端 Propeller 与最近执行历史；`trace` 展示完整事件明细；`reportValidation` 展示观点—证据支撑率、覆盖率、一致性、证据数量与问题清单；`contextEntries` 展示交互、意图、认知、规划、执行、资源六层上下文账本快照；`intents` 展示主报告意图、附属意图、可交付物与许愿项，详见 `docs/报告检验设计.md`。

---

## 10. 当前测试覆盖

- `StateGraphTest`：状态机条件边与终态
- `PlanTest`：计划树层次初始化、埋点回退
- `DefaultLoomEngineTest`：单工具成功、工具失败平替
- `LoomControllerTest`：Demo HTTP 接口

---

## 11. 设计红线

1. **计划层和执行层必须分开。**
2. **Plan 只有未确定和已确定两种状态。**
3. **未确定 Plan 只操作 pendingPlans。**
4. **已确定 Plan 只包含一个 Propeller。**
5. **Propeller 不负责递归，只负责调用有限工具。**
6. **工具失败只切换工具，不重新规划。**
7. **计划失败才切换计划或重置计划树。**
