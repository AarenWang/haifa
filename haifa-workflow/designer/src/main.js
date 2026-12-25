import Modeler from 'bpmn-js/lib/Modeler';
import 'bpmn-js/dist/assets/diagram-js.css';
import 'bpmn-js/dist/assets/bpmn-font/css/bpmn.css';
import './style.css';
import flowable from './flowable.json';
import expense from '../../src/main/resources/processes/expense-reimbursement.bpmn20.xml?raw';

const get = id => document.getElementById(id);
const modeler = new Modeler({ container: get('canvas'), moddleExtensions: { flowable } });
const registry = modeler.get('elementRegistry');
const selection = modeler.get('selection');
const canvas = modeler.get('canvas');
const modeling = modeler.get('modeling');
const moddle = modeler.get('moddle');
const commandStack = modeler.get('commandStack');
const exampleName = 'expense-reimbursement.bpmn20.xml';
let filename = exampleName;
let loaded = false;

function status(message) {
  get('status').textContent = message;
}

function refresh() {
  const current = selection.get().length === 1 ? selection.get()[0] : undefined;
  const options = registry.filter(element => element !== canvas.getRootElement() && !element.labelTarget);
  get('element').replaceChildren(new Option('选择节点或连线', ''), ...options.map(element =>
    new Option(element.businessObject.name
      ? element.businessObject.name + ' · ' + element.id
      : element.id, element.id)
  ));
  get('element').value = current?.id ?? '';
  get('undo').disabled = !loaded || !commandStack.canUndo();
  get('redo').disabled = !loaded || !commandStack.canRedo();
  for (const id of ['export', 'fit', 'zoom-in', 'zoom-out', 'element']) get(id).disabled = !loaded;
  renderProperties(loaded ? current ?? canvas.getRootElement() : undefined);
}

function renderProperties(element) {
  const panel = get('properties');
  panel.replaceChildren();
  if (!element) return;
  const node = element.businessObject;
  const identifier = document.createElement('p');
  identifier.textContent = node.id;
  panel.append(identifier);

  const update = properties => modeling.updateProperties(element, properties);
  field('名称', node.name, value => update({ name: value || undefined }));
  if (node.$type === 'bpmn:Process') {
    field('可执行', node.isExecutable, value => update({ isExecutable: value }), 'checkbox');
  }
  if (node.$type === 'bpmn:UserTask') {
    field('负责人', node.get('flowable:assignee'), value => update({ 'flowable:assignee': value || undefined }));
    field('候选组', node.get('flowable:candidateGroups'), value => update({ 'flowable:candidateGroups': value || undefined }));
  }
  if (node.$type === 'bpmn:ServiceTask') {
    field('Java Delegate 类', node.get('flowable:class'), value => update({ 'flowable:class': value || undefined }));
  }
  if (node.$type === 'bpmn:SequenceFlow') {
    field('条件表达式', node.conditionExpression?.body, value => update({
      conditionExpression: value.trim() ? expression(value) : undefined
    }), 'textarea');
    const source = registry.get(node.sourceRef.id);
    if (['bpmn:ExclusiveGateway', 'bpmn:InclusiveGateway', 'bpmn:ComplexGateway'].includes(source.type)
        || source.businessObject.$instanceOf('bpmn:Activity')) {
      field('设为默认路径', node.sourceRef.default === node, value =>
        modeling.updateProperties(source, { default: value ? node : undefined }), 'checkbox');
    }
  }
  if (node.$type === 'bpmn:BoundaryEvent') {
    field('中断附着任务', node.cancelActivity !== false, value => update({ cancelActivity: value }), 'checkbox');
    const timer = node.eventDefinitions?.find(definition => definition.$type === 'bpmn:TimerEventDefinition');
    if (timer) {
      for (const [property, label] of [['timeDuration', '持续时间'], ['timeDate', '触发时间'], ['timeCycle', '重复周期']]) {
        field(label, timer[property]?.body, value => {
          const properties = { [property]: value.trim() ? expression(value.trim()) : undefined };
          if (value.trim()) {
            for (const other of ['timeDuration', 'timeDate', 'timeCycle']) {
              if (other !== property) properties[other] = undefined;
            }
          }
          modeling.updateModdleProperties(element, timer, properties);
        });
      }
    }
  }

  function field(label, value, commit, type = 'text') {
    const wrapper = document.createElement('label');
    wrapper.textContent = label;
    const input = document.createElement(type === 'textarea' ? 'textarea' : 'input');
    if (type !== 'textarea') input.type = type;
    if (type === 'checkbox') input.checked = Boolean(value);
    else input.value = value ?? '';
    input.addEventListener('change', () => commit(type === 'checkbox' ? input.checked : input.value));
    wrapper.append(input);
    panel.append(wrapper);
  }
}

function expression(body) {
  return moddle.create('bpmn:FormalExpression', { body });
}

async function load(xml, name) {
  loaded = false;
  get('open').disabled = get('example').disabled = true;
  refresh();
  try {
    const { warnings } = await modeler.importXML(xml);
    filename = name.replace(/(?:\.bpmn20\.xml|\.bpmn|\.xml)$/i, '') + '.bpmn20.xml';
    canvas.zoom('fit-viewport');
    loaded = true;
    status(warnings.length
      ? filename + '\n导入警告：' + warnings.map(warning => warning.message).join('\n')
      : '已载入 ' + filename);
  } catch (error) {
    status('无法打开 BPMN：' + error.message);
  } finally {
    get('open').disabled = get('example').disabled = false;
    refresh();
  }
}

modeler.on(['selection.changed', 'commandStack.changed'], refresh);
get('element').addEventListener('change', ({ target }) => {
  const element = registry.get(target.value);
  if (element) canvas.scrollToElement(element);
  selection.select(element ?? []);
});
get('open').onclick = () => get('file').click();
get('file').onchange = async ({ target }) => {
  const file = target.files[0];
  target.value = '';
  if (!file) return;
  try {
    await load(await file.text(), file.name);
  } catch (error) {
    status('无法读取文件：' + error.message);
  }
};
get('example').onclick = () => load(expense, exampleName);
get('undo').onclick = () => commandStack.undo();
get('redo').onclick = () => commandStack.redo();
get('fit').onclick = () => canvas.zoom('fit-viewport');
get('zoom-in').onclick = () => canvas.zoom(canvas.zoom() * 1.25, 'auto');
get('zoom-out').onclick = () => canvas.zoom(canvas.zoom() / 1.25, 'auto');
get('export').onclick = async () => {
  try {
    const { xml } = await modeler.saveXML({ format: true });
    const url = URL.createObjectURL(new Blob([xml], { type: 'application/xml' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    link.click();
    window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    status('已导出 ' + filename);
  } catch (error) {
    status('无法导出 BPMN：' + error.message);
  }
};

load(expense, exampleName);
