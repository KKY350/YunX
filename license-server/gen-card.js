#!/usr/bin/env node
/**
 * 生成卡密并写入 data/cards.json。
 *
 * 用法：
 *   node gen-card.js --days 30 --devices 1 --plan monthly --count 10
 *   node gen-card.js 30 1 monthly 10
 *
 * days=0 表示永久卡；devices 表示允许绑定的设备数。
 */

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const DATA_FILE = process.env.LICENSE_DATA_FILE || path.join(__dirname, 'data', 'cards.json');

function parseArgs(argv) {
  const args = { days: 0, devices: 1, plan: 'standard', count: 1 };
  const positional = [];

  for (let i = 2; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg.startsWith('--')) {
      const [name, value] = arg.slice(2).split('=');
      if (name === 'days') args.days = Number(value);
      if (name === 'devices') args.devices = Number(value);
      if (name === 'plan') args.plan = String(value);
      if (name === 'count') args.count = Number(value);
    } else {
      positional.push(arg);
    }
  }

  if (positional[0] !== undefined) args.days = Number(positional[0]);
  if (positional[1] !== undefined) args.devices = Number(positional[1]);
  if (positional[2] !== undefined) args.plan = String(positional[2]);
  if (positional[3] !== undefined) args.count = Number(positional[3]);

  args.days = Math.max(0, Number.isFinite(args.days) ? args.days : 0);
  args.devices = Math.max(1, Number.isFinite(args.devices) ? args.devices : 1);
  args.count = Math.max(1, Number.isFinite(args.count) ? args.count : 1);
  return args;
}

function generateCardKey() {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const bytes = crypto.randomBytes(16);
  let raw = '';
  for (let i = 0; i < 16; i += 1) {
    raw += alphabet[bytes[i] % alphabet.length];
    if (i === 3 || i === 7 || i === 11) raw += '-';
  }
  return raw;
}

function main() {
  const args = parseArgs(process.argv);
  fs.mkdirSync(path.dirname(DATA_FILE), { recursive: true });

  let data = { cards: [] };
  if (fs.existsSync(DATA_FILE)) {
    data = JSON.parse(fs.readFileSync(DATA_FILE, 'utf8'));
    if (!Array.isArray(data.cards)) data.cards = [];
  }

  const created = [];
  for (let i = 0; i < args.count; i += 1) {
    const key = generateCardKey();
    const card = {
      key,
      plan: args.plan,
      durationDays: args.days,
      maxDevices: args.devices,
      status: 'unused',
      createdAt: Date.now(),
      activatedAt: null,
      expiresAt: null,
      devices: [],
      token: null
    };
    data.cards.push(card);
    created.push(key);
  }

  const tmp = `${DATA_FILE}.tmp-${process.pid}`;
  fs.writeFileSync(tmp, JSON.stringify(data, null, 2));
  fs.renameSync(tmp, DATA_FILE);

  console.log(`已生成 ${created.length} 张卡密，写入 ${DATA_FILE}`);
  created.forEach((key) => console.log(key));
}

main();
