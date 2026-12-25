import { expect, test } from '@playwright/test';
import { readFile } from 'node:fs/promises';

const original = await readFile(
  new URL('../../src/main/resources/processes/expense-reimbursement.bpmn20.xml', import.meta.url), 'utf8'
);

test.beforeEach(async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('status')).toHaveText('已载入 expense-reimbursement.bpmn20.xml');
});

test('drag and export without changing Flowable semantics', async ({ page }, info) => {
  const submit = page.locator('[data-element-id="submitExpense"] .djs-visual').first();
  const box = await submit.boundingBox();
  const dragX = box.x + box.width / 2;
  const dragY = box.y + box.height / 2;
  await page.mouse.move(dragX, dragY);
  await page.mouse.down();
  await page.mouse.move(dragX, dragY - 40, { steps: 10 });
  await page.mouse.up();
  await expect(page.getByRole('button', { name: '撤销', exact: true })).toBeEnabled();
  await page.getByRole('button', { name: '撤销', exact: true }).click();
  await page.getByRole('button', { name: '重做', exact: true }).click();

  const file = info.outputPath('layout.bpmn20.xml');
  const exported = await download(page, file);
  const before = await snapshot(page, original);
  const after = await snapshot(page, exported);
  expect(after.submitY).not.toBe(before.submitY);
  expect(after.process).toEqual(before.process);

  await page.locator('#file').setInputFiles(file);
  await expect(page.getByRole('status')).toHaveText('已载入 layout.bpmn20.xml');
  await page.getByLabel('定位节点或连线').selectOption('paymentTimeout');
  await expect(page.getByLabel('持续时间')).toHaveValue('PT48H');
  await expect(page.getByLabel('中断附着任务')).not.toBeChecked();
});

test('edit both manager conditions and export the 6000 threshold', async ({ page }, info) => {
  let expected = original;
  for (const [id, operator] of [['flowManagerApprovedSmall', '<='], ['flowManagerApprovedLarge', '>']]) {
    const oldCondition = '${approved == true && amount ' + operator + ' 5000}';
    const newCondition = oldCondition.replace('5000', '6000');
    await page.getByLabel('定位节点或连线').selectOption(id);
    const condition = page.getByLabel('条件表达式');
    await expect(condition).toHaveValue(oldCondition);
    await condition.fill(newCondition);
    await condition.press('Tab');
    await expect(condition).toHaveValue(newCondition);
    expected = expected.replace(oldCondition, newCondition);
  }
  const exported = await download(page, info.outputPath('threshold-6000.bpmn20.xml'));
  expect((await snapshot(page, exported)).process).toEqual((await snapshot(page, expected)).process);
});

async function download(page, file) {
  const pending = page.waitForEvent('download');
  await page.getByRole('button', { name: '导出 BPMN' }).click();
  const downloaded = await pending;
  await downloaded.saveAs(file);
  return readFile(file, 'utf8');
}

function snapshot(page, xml) {
  return page.evaluate(source => {
    const bpmn = 'http://www.omg.org/spec/BPMN/20100524/MODEL';
    const bpmnDi = 'http://www.omg.org/spec/BPMN/20100524/DI';
    const dc = 'http://www.omg.org/spec/DD/20100524/DC';
    const doc = new DOMParser().parseFromString(source, 'application/xml');
    if (doc.querySelector('parsererror')) throw new Error('Invalid BPMN XML');
    const process = doc.getElementsByTagNameNS(bpmn, 'process')[0];
    const shape = [...doc.getElementsByTagNameNS(bpmnDi, 'BPMNShape')]
      .find(candidate => candidate.getAttribute('bpmnElement') === 'submitExpense');
    return {
      process: normalize(process),
      submitY: shape.getElementsByTagNameNS(dc, 'Bounds')[0].getAttribute('y')
    };

    function normalize(element) {
      const attributes = Object.fromEntries([...element.attributes]
        .filter(attr => attr.namespaceURI !== 'http://www.w3.org/2000/xmlns/')
        .map(attr => {
          const value = attr.namespaceURI === 'http://www.w3.org/2001/XMLSchema-instance' && attr.localName === 'type'
            ? attr.value.replace(/^[^:]+:/, '')
            : attr.value;
          return [`${attr.namespaceURI ?? ''}:${attr.localName}`, value];
        }));
      const children = [...element.children].map(normalize);
      const text = [...element.childNodes].filter(node => [3, 4].includes(node.nodeType))
        .map(node => node.nodeValue).join('').trim();
      return { type: element.localName, attributes, children, text };
    }
  }, xml);
}
