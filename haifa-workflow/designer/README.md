# BPMN 流程设计器

需要 Node.js 22.12+。在本目录运行：

```sh
npm ci
npm run dev
```

打开终端显示的地址。页面默认加载报销流程，可拖动节点、添加节点、连线及撤销重做。点击图上元素，或用右侧下拉框按 ID 找到节点和连线，然后编辑属性。输入框在失焦时应用修改。

右侧面板可编辑任务负责人、候选组、Java Delegate、连线条件、默认路径，以及边界定时器和中断选项。「打开 BPMN」支持包含 BPMN DI 布局的本地文件。目前只给仓库自带的报销示例补了布局。

点击「导出 BPMN」下载 XML。确认修改后，可将文件放回 `haifa-workflow/src/main/resources/processes/`，或者直接把绝对路径作为 `ExpenseReimbursementDemoApp` 的第一个程序参数运行。设计器在浏览器内编辑文件，部署由本地 Demo 使用 Flowable 和内存 H2 完成。

## 复跑验收

在本目录运行 `npx playwright install chromium` 和 `npm test`。也可设置环境变量 `PLAYWRIGHT_CHANNEL=chrome` 使用已安装的 Chrome。测试在浏览器中拖动节点、重导入文件并编辑两条金额条件，导出的验收文件在 `test-results/` 下。

在 IDE 中运行 `org.wrj.workflow.demo.ExpenseReimbursementDemoApp`，依次设置以下程序参数。路径含空格时用双引号包住。

| 参数 | 检查 |
| --- | --- |
| `<layout.bpmn20.xml 的绝对路径>` | 部署布局版并执行原有五个报销场景 |
| `<layout.bpmn20.xml 的绝对路径> parallel-audit` | 5,500 元经过部门经理后出现财务和合规任务 |
| `<threshold-6000.bpmn20.xml 的绝对路径> payment` | 5,500 元经过部门经理后直接出现付款任务 |

布局版仍使用 5,000 元门槛。6,000 元仅用于浏览器导出的规则变更验收文件。
