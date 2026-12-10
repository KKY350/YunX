#!/usr/bin/env node
/**
 * YunX 卡密验证服务（零第三方依赖，Node.js 18+）。
 *
 * 部署：
 *   LICENSE_ADMIN_TOKEN=change-me LICENSE_DATA_FILE=./data/cards.json PORT=8787 node server.js
 *
 * 云函数/Web 函数：监听 process.env.PORT 即可；建议前面挂 HTTPS 网关或 Nginx/Caddy。
 * 数据文件是 JSON，适合小规模使用；量大后可把 readData/writeData 换成 MySQL/PostgreSQL/Redis。
 */

const http = require('http');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const DATA_FILE = process.env.LICENSE_DATA_FILE || path.join(__dirname, 'data', 'cards.json');
const PORT = Number(process.env.PORT || 8787);
const ADMIN_TOKEN = process.env.LICENSE_ADMIN_TOKEN || '';

function ensureDataFile() {
  fs.mkdirSync(path.dirname(DATA_FILE), { recursive: true });
  if (!fs.existsSync(DATA_FILE)) {
    fs.writeFileSync(DATA_FILE, JSON.stringify({ cards: [] }, null, 2));
  }
}

function readData() {
  ensureDataFile();
  try {
    const parsed = JSON.parse(fs.readFileSync(DATA_FILE, 'utf8'));
    if (!parsed || !Array.isArray(parsed.cards)) return { cards: [] };
    return parsed;
  } catch (error) {
    throw new Error(`卡密数据文件损坏：${error.message}`);
  }
}

function writeData(data) {
  ensureDataFile();
  const tmp = `${DATA_FILE}.tmp-${process.pid}-${Date.now()}`;
  fs.writeFileSync(tmp, JSON.stringify(data, null, 2));
  fs.renameSync(tmp, DATA_FILE);
}

function normalizeKey(key) {
  return String(key || '').trim().toUpperCase().replace(/\s+/g, '');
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

function randomToken() {
  return crypto.randomBytes(32).toString('hex');
}

function nowMs() {
  return Date.now();
}

function isCardExpired(card, now = nowMs()) {
  return Boolean(card.expiresAt && Number(card.expiresAt) > 0 && Number(card.expiresAt) <= now);
}

function activate(body) {
  const key = normalizeKey(body.cardKey);
  const deviceId = String(body.deviceId || '').trim();

  if (!key) return { status: 400, ok: false, message: '请输入卡密' };
  if (!deviceId) return { status: 400, ok: false, message: '缺少设备标识' };

  const data = readData();
  const card = data.cards.find((item) => normalizeKey(item.key) === key);

  if (!card) return { status: 404, ok: false, message: '卡密不存在' };
  if (card.status === 'revoked') {
    return { status: 403, ok: false, message: '卡密已被停用' };
  }
  if (isCardExpired(card)) {
    card.status = 'expired';
    writeData(data);
    return { status: 403, ok: false, message: '卡密已过期' };
  }

  card.devices = Array.isArray(card.devices) ? card.devices : [];
  if (!card.devices.includes(deviceId)) {
    const maxDevices = Math.max(1, Number(card.maxDevices || 1));
    if (card.devices.length >= maxDevices) {
      return {
        status: 403,
        ok: false,
        message: `该卡密已绑定 ${card.devices.length} 台设备，超过上限 ${maxDevices} 台`
      };
    }

    card.devices.push(deviceId);
    if (!card.activatedAt) card.activatedAt = nowMs();

    const durationDays = Number(card.durationDays || 0);
    if (durationDays > 0 && !card.expiresAt) {
      card.expiresAt = card.activatedAt + durationDays * 24 * 60 * 60 * 1000;
    }
    card.status = 'active';
  }

  if (isCardExpired(card)) {
    card.status = 'expired';
    writeData(data);
    return { status: 403, ok: false, message: '卡密已过期' };
  }

  card.token = randomToken();
  card.lastActivatedAt = nowMs();
  writeData(data);

  return {
    status: 200,
    ok: true,
    token: card.token,
    expiresAt: Number(card.expiresAt || 0),
    plan: card.plan || 'standard',
    message: '激活成功'
  };
}

function verify(body) {
  const token = String(body.token || '').trim();
  const deviceId = String(body.deviceId || '').trim();

  if (!token || !deviceId) {
    return { status: 400, ok: false, message: '缺少授权令牌或设备标识' };
  }

  const data = readData();
  const card = data.cards.find((item) => item.token && item.token === token);

  if (!card) {
    return { status: 401, ok: false, message: '授权不存在或已失效' };
  }
  if (!Array.isArray(card.devices) || !card.devices.includes(deviceId)) {
    return { status: 403, ok: false, message: '设备不匹配' };
  }
  if (card.status === 'revoked') {
    return { status: 403, ok: false, message: '卡密已被停用' };
  }
  if (isCardExpired(card)) {
    card.status = 'expired';
    writeData(data);
    return { status: 403, ok: false, message: '卡密已过期' };
  }

  return {
    status: 200,
    ok: true,
    expiresAt: Number(card.expiresAt || 0),
    plan: card.plan || 'standard',
    message: '验证通过'
  };
}

function createCard(body, adminTokenFromHeader) {
  const adminToken = String(body.adminToken || adminTokenFromHeader || '').trim();
  if (!ADMIN_TOKEN || adminToken !== ADMIN_TOKEN) {
    return { status: 401, ok: false, message: '无管理权限' };
  }

  const key = normalizeKey(body.key || generateCardKey());
  const data = readData();
  if (data.cards.some((item) => normalizeKey(item.key) === key)) {
    return { status: 409, ok: false, message: '卡密已存在' };
  }

  const card = {
    key,
    plan: String(body.plan || 'standard'),
    durationDays: Math.max(0, Number(body.durationDays || 0)),
    maxDevices: Math.max(1, Number(body.maxDevices || 1)),
    status: 'unused',
    createdAt: nowMs(),
    activatedAt: null,
    expiresAt: null,
    devices: [],
    token: null
  };

  data.cards.push(card);
  writeData(data);
  return { status: 200, ok: true, card };
}

function sendJson(res, status, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type, X-Admin-Token',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS'
  });
  res.end(body);
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;

    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > 1_000_000) {
        reject(new Error('请求体过大'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });

    req.on('end', () => {
      if (chunks.length === 0) {
        resolve({});
        return;
      }
      try {
        resolve(JSON.parse(Buffer.concat(chunks).toString('utf8')));
      } catch (error) {
        reject(new Error('JSON 格式错误'));
      }
    });

    req.on('error', reject);
  });
}

const server = http.createServer(async (req, res) => {
  if (req.method === 'OPTIONS') {
    sendJson(res, 204, {});
    return;
  }

  const url = new URL(req.url, `http://${req.headers.host || 'localhost'}`);

  try {
    if (req.method === 'GET' && url.pathname === '/health') {
      sendJson(res, 200, { ok: true, time: nowMs() });
      return;
    }

    if (req.method === 'POST' && url.pathname === '/api/license/activate') {
      const result = activate(await readBody(req));
      sendJson(res, result.status, result);
      return;
    }

    if (req.method === 'POST' && url.pathname === '/api/license/verify') {
      const result = verify(await readBody(req));
      sendJson(res, result.status, result);
      return;
    }

    if (req.method === 'POST' && url.pathname === '/admin/cards') {
      const body = await readBody(req);
      const result = createCard(body, req.headers['x-admin-token']);
      sendJson(res, result.status, result);
      return;
    }

    sendJson(res, 404, { ok: false, message: 'Not Found' });
  } catch (error) {
    sendJson(res, 400, { ok: false, message: error.message || '请求失败' });
  }
});

if (require.main === module) {
  server.listen(PORT, () => {
    console.log(`YunX license server listening on http://0.0.0.0:${PORT}`);
  });
}

module.exports = {
  server,
  activate,
  verify,
  createCard,
  readData,
  writeData,
  normalizeKey,
  generateCardKey
};
