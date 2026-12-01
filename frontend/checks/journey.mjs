import { chromium, expect } from 'playwright/test';

const browser = await chromium.launch({
  channel: process.env.PW_CHANNEL || 'chrome',
  headless: true,
});
const base = process.env.DESK_UI;
if (!base) throw new Error('Run via npm test so the browser uses isolated demo data.');
const claimant = await browser.newPage();
const staff = await browser.newPage();
const errors = [];
for (const page of [claimant, staff]) page.on('pageerror', (error) => errors.push(error.message));
async function enter(page, account) {
  await page.goto(base);
  await page.getByLabel('Demo account').selectOption(account);
  await page.getByRole('button', { name: 'Open workspace' }).click();
  await expect(
    page.getByRole('heading', { name: account === 'alex' ? 'My claims' : 'Team workspace' }),
  ).toBeVisible();
}
async function report(kind, market) {
  await claimant.getByRole('link', { name: 'Report an incident' }).click();
  await claimant.getByLabel('Claim type').selectOption(kind);
  await claimant.getByLabel('Market', { exact: true }).selectOption(market);
  await claimant.getByLabel('Incident date').fill('2025-05-01');
  await claimant.getByLabel('Claimed amount').fill('3000');
  await claimant.getByLabel('What happened?').fill('Water damaged the kitchen wall.');
  await claimant.getByRole('button', { name: 'Submit claim' }).click();
  const heading = claimant.getByRole('heading', { name: /^CD-/ });
  await expect(heading).toBeVisible();
  return heading.textContent();
}
try {
  await enter(claimant, 'alex');
  await enter(staff, 'mira');
  const ref = await report('PROPERTY', 'MY');
  // The staff view was already open when the claim was submitted.
  await expect(staff.getByRole('link', { name: ref })).toBeVisible({ timeout: 17000 });
  await staff.getByRole('link', { name: ref }).click();
  await staff.getByRole('button', { name: 'Take claim' }).click();
  await staff.getByLabel('Estimated reserve').fill('2000');
  await staff.getByRole('button', { name: 'Save estimate' }).click();
  await expect(staff.getByText('MYR 2,000.00', { exact: true })).toBeVisible();
  await staff.getByLabel('Question for claimant').fill('Which room was damaged?');
  await staff.getByRole('button', { name: 'Send question' }).click();
  await expect(staff.getByText('Awaiting information', { exact: true })).toBeVisible();
  await claimant.getByRole('button', { name: 'Refresh' }).click();
  await claimant.getByLabel('Your response').fill('The kitchen.');
  await claimant.getByRole('button', { name: 'Send response' }).click();
  await expect(claimant.getByText('In review', { exact: true })).toBeVisible();
  await staff.getByRole('button', { name: 'Refresh' }).click();
  await staff.getByLabel('Settlement amount').fill('1600');
  await staff.getByLabel('Reason for claimant').fill('Repairs approved.');
  await staff.getByRole('button', { name: 'Record decision' }).click();
  await expect(staff.getByText('Settled', { exact: true })).toBeVisible();
  await claimant.getByRole('button', { name: 'Refresh' }).click();
  await expect(claimant.getByText('MYR 1,600.00', { exact: true })).toBeVisible();
  await expect(async () => {
    await claimant.getByRole('button', { name: 'Refresh' }).click();
    await expect(claimant.getByText('Decision notice delivered')).toBeVisible({ timeout: 1500 });
  }).toPass({ timeout: 20000 });
  await claimant.getByRole('link', { name: 'My claims' }).click();
  const second = await report('MOTOR', 'SG');
  await staff.getByRole('link', { name: 'Team workspace' }).click();
  await staff.getByRole('link', { name: second }).click();
  await staff.getByRole('button', { name: 'Take claim' }).click();
  await staff.getByLabel('Outcome').selectOption('REJECTED');
  await staff.getByLabel('Reason for claimant').fill('Outside the demo cover period.');
  await staff.getByRole('button', { name: 'Record decision' }).click();
  await expect(staff.getByText('Rejected', { exact: true })).toBeVisible();
  await claimant.getByRole('button', { name: 'Refresh' }).click();
  await expect(claimant.getByRole('heading', { name: 'Decision', exact: true })).toBeVisible();
  await expect(claimant.getByText('Outside the demo cover period.').first()).toBeVisible();
  await staff.getByRole('link', { name: 'Team workspace' }).click();
  await staff.getByRole('button', { name: 'All', exact: true }).click();
  await expect(staff.getByRole('link', { name: ref })).toBeVisible();
  await expect(staff.getByRole('link', { name: second })).toBeVisible();
  await staff.setViewportSize({ width: 390, height: 844 });
  const overflow = await staff.evaluate(
    () => document.documentElement.scrollWidth > window.innerWidth,
  );
  expect(overflow).toBe(false);
  expect(errors).toEqual([]);
  console.log(
    'Passed: two roles, live queue refresh, reserve, request and reply, settlement, notice, rejection, mobile width.',
  );
} finally {
  await browser.close();
}
