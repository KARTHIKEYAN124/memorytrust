import { createHash, randomBytes, randomUUID, scrypt, timingSafeEqual } from 'node:crypto';
import { promisify } from 'node:util';
import { z } from 'zod';
import { NextRequest, NextResponse } from 'next/server';
import { workspace } from '@/lib/workspace';
import type { Agent, Memory, MemoryConflict, RepairWorkflow, SecurityIncident, User, UserSettings } from '@/types';
import { BlobNotFoundError, BlobPreconditionFailedError, del, get, head, put } from '@vercel/blob';

export const dynamic = 'force-dynamic';
export const runtime = 'nodejs';
export const maxDuration = 30;
const derive = promisify(scrypt);
const hash = (value: string) => createHash('sha256').update(value).digest('hex');
const cookie = 'memorytrust_token';
const ttl = 86400;
const credentials = z.object({
  email: z.string().trim().email().max(254).toLowerCase(),
  password: z.string().min(8).max(256),
});
export type Account = {
  user: User;
  settings: UserSettings;
  salt: string;
  digest: string;
  sessions: { key: string; expires: number }[];
  memories: Memory[];
  agents: Agent[];
  conflicts: MemoryConflict[];
  incidents: SecurityIncident[];
  repairs: RepairWorkflow[];
};

function response(data: unknown, status = 200, token?: string) {
  const result = NextResponse.json(
    status < 400 ? { success: true, data } : { success: false, error: { message: data } },
    { status, headers: { 'Cache-Control': 'private, no-store' } }
  );
  if (token !== undefined)
    result.cookies.set(cookie, token, {
      httpOnly: true,
      secure: process.env.NODE_ENV === 'production',
      sameSite: 'lax',
      path: '/',
      maxAge: token ? ttl : 0,
    });
  return result;
}

async function handle(req: NextRequest, { params }: { params: Promise<{ path: string[] }> }) {
  const { path: parts } = await params;
  const path = parts.join('/');
  const method = req.method;
  const isAuth = method === 'POST' && ['auth/login', 'auth/register'].includes(path);
  const logout = method === 'POST' && path === 'auth/logout';
  const origin = req.headers.get('origin');
  if (method !== 'GET' && origin && new URL(origin).host !== req.headers.get('host'))
    return response('Invalid origin', 403);
  try {
    const raw = ['POST', 'PUT', 'DELETE'].includes(method) ? await req.text() : '';
    if (raw.length > 32000) return response('Input is too large', 413);
    const input = z.record(z.string(), z.unknown()).parse(JSON.parse(raw || '{}'));
    const auth = isAuth ? credentials.parse(input) : null;
    const [id, secret] = (req.cookies.get(cookie)?.value || '').split('.');
    const key = auth ? hash(auth.email) : id;
    const denied = () => (logout ? response(true, 200, '') : response('Please sign in again.', 401, ''));
    if (path === 'auth/me' && !secret) return response(null);
    if (!auth && (!/^[a-f0-9]{64}$/.test(key) || !secret)) return denied();
    const file = 'accounts/' + key + '.json';
    // Read the origin version before the body. CDN content encoding can change
    // the response ETag. Conditional updates must use the storage ETag.
    const version =
      method === 'GET'
        ? null
        : await head(file).catch((error) => {
            if (error instanceof BlobNotFoundError) return null;
            throw error;
          });
    const stored = await get(file, { access: 'private', useCache: false }).catch((error) => {
      if (error instanceof BlobNotFoundError) return null;
      throw error;
    });
    if (stored && stored.statusCode !== 200) return response('Storage unavailable', 503);
    let account: Account | null = stored ? await new Response(stored.stream).json() : null;
    const now = new Date().toISOString();
    let data: unknown, token: string | undefined;
    if (auth) {
      const salt = account?.salt || randomBytes(16).toString('hex');
      const derived = (await derive(auth.password, salt, 64)) as Buffer;
      if (path === 'auth/register') {
        if (account) return response('This account already exists. Sign in instead.', 409);
        const name = z.string().trim().min(1).max(100).parse(input.name);
        if (input.confirmPassword !== auth.password) return response('Passwords must match', 400);
        const userId = randomUUID();
        account = {
          salt,
          digest: derived.toString('hex'),
          sessions: [],
          memories: [],
          agents: [],
          conflicts: [],
          incidents: [],
          repairs: [],
          user: { id: userId, email: auth.email, name, role: 'user', createdAt: now, updatedAt: now },
          settings: {
            userId,
            theme: 'light',
            display: { compactMode: false, expandedGraphView: false, itemsPerPage: 20 },
            notifications: {
              emailNotifications: false,
              securityAlerts: false,
              conflictAlerts: false,
              dailyDigest: false,
            },
            privacy: { dataRetention: 'never', shareAnalytics: false, allowExternalSharing: false },
          },
        };
      }
      if (!account || !timingSafeEqual(derived, Buffer.from(account.digest, 'hex')))
        return response('Incorrect email or password.', 401);
      const nonce = randomBytes(32).toString('hex');
      token = key + '.' + nonce;
      account.sessions = account.sessions.filter((s) => s.expires > Date.now()).slice(-4);
      account.sessions.push({ key: hash(nonce), expires: Date.now() + ttl * 1000 });
      data = { user: account.user, expiresIn: ttl };
    } else {
      const sessionKey = hash(secret);
      if (!account || !account.sessions.some((s) => s.key === sessionKey && s.expires > Date.now())) return denied();
      if (path === 'auth/account' && method === 'DELETE' && version) {
        const pass = z.string().min(8).max(256).parse(input.password);
        const derived = (await derive(pass, account.salt, 64)) as Buffer;
        if (!timingSafeEqual(derived, Buffer.from(account.digest, 'hex'))) return response('Incorrect password', 403);
        await del(version.url, { ifMatch: version.etag });
        return response(true, 200, '');
      }
      if (logout) {
        account.sessions = account.sessions.filter((s) => s.key !== sessionKey);
        data = true;
        token = '';
      } else {
        data = workspace(account, method, parts, req.nextUrl.searchParams, input);
        if (data === undefined) return response('Not found', 404);
        if (method === 'GET') return response(data);
      }
    }
    const body = JSON.stringify(account);
    if (Buffer.byteLength(body) > 3000000 && !logout) return response('Workspace size limit reached.', 413);
    await put(file, body, {
      access: 'private',
      contentType: 'application/octet-stream',
      addRandomSuffix: false,
      ...(version ? { allowOverwrite: true, ifMatch: version.etag } : { allowOverwrite: false }),
    });
    return response(data, 200, token);
  } catch (e) {
    if (e instanceof z.ZodError || e instanceof SyntaxError) return response('Check the submitted fields.', 400);
    if (e instanceof BlobPreconditionFailedError) return response('Workspace changed. Refresh and retry.', 409);
    console.error('Storage error', e instanceof Error ? e.name : 'unknown');
    return response('Unable to access the workspace. Try again shortly.', 503);
  }
}
export { handle as GET, handle as POST, handle as PUT, handle as DELETE };
