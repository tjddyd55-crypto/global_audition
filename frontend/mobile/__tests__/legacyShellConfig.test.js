// Regression tests for the existing native shell configuration on main.
// Exercise the actual TypeScript modules without loading native Expo modules.
const fs = require('node:fs');
const path = require('node:path');
const ts = require('typescript');
const eas = require('../eas.json');

function loadTs(relativePath, env, extra = {}) {
  const file = path.join(__dirname, '..', relativePath);
  const { outputText } = ts.transpileModule(fs.readFileSync(file, 'utf8'), {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2020, esModuleInterop: true },
    fileName: file,
  });
  const mod = { exports: {} };
  const mockRequire = (name) => {
    if (name === 'expo-constants') return { expoConfig: { extra } };
    throw new Error('Unexpected native import in config test: ' + name);
  };
  new Function('module', 'exports', 'require', 'process', outputText)(
    mod, mod.exports, mockRequire, { env },
  );
  return mod.exports;
}

function buildConfig(env) {
  return loadTs('app.config.ts', env).default({ config: {} });
}

test('preview and production build profiles route to separate HTTPS hosts and OTA channels', () => {
  const preview = eas.build.preview;
  const prod = eas.build.production;
  const apk = eas.build['production-apk'];
  expect(preview.distribution).toBe('internal');
  expect(preview.channel).toBe('preview');
  expect(prod.channel).toBe('production');
  expect(apk.channel).toBe(prod.channel);
  const previewUrl = new URL(preview.env.EXPO_PUBLIC_WEB_URL);
  const prodUrl = new URL(prod.env.EXPO_PUBLIC_WEB_URL);
  expect(previewUrl.protocol).toBe('https:');
  expect(prodUrl.protocol).toBe('https:');
  expect(previewUrl.host).not.toBe(prodUrl.host);
  expect(apk.env.EXPO_PUBLIC_WEB_URL).toBe(prod.env.EXPO_PUBLIC_WEB_URL);
  for (const profile of [preview, prod, apk]) {
    const config = buildConfig(profile.env);
    expect(config.extra.webUrl).toBe(profile.env.EXPO_PUBLIC_WEB_URL);
    expect(config.extra.allowedHosts).toContain(new URL(config.extra.webUrl).host);
  }
});

test('host fallback is derived from the configured web URL, not a different environment', () => {
  const config = buildConfig({ EXPO_PUBLIC_WEB_URL: ' https://staging.example.invalid:8443/path ' });
  expect(config.extra.webUrl).toBe('https://staging.example.invalid:8443/path');
  expect(config.extra.allowedHosts).toEqual(['staging.example.invalid:8443']);
});

test('explicit allowed hosts are normalized and unrelated or deceptive domains are excluded', () => {
  const config = buildConfig({
    EXPO_PUBLIC_WEB_URL: 'https://app.example.invalid',
    EXPO_PUBLIC_ALLOWED_HOSTS: ' APP.EXAMPLE.INVALID, , other.example.invalid ',
  });
  expect(config.extra.allowedHosts).toEqual(['app.example.invalid', 'other.example.invalid']);
  const runtime = loadTs('src/config/env.ts', {}, config.extra);
  expect(runtime.isInternalUrl('https://app.example.invalid/a')).toBe(true);
  expect(runtime.isInternalUrl('https://other.example.invalid/')).toBe(true);
  expect(runtime.isInternalUrl('https://app.example.invalid.attacker.invalid/')).toBe(false);
  expect(runtime.isInternalUrl('https://app.example.invalid@attacker.invalid/')).toBe(false);
  expect(runtime.isInternalUrl('https://app.example.invalid:8443/')).toBe(false);
  expect(runtime.isInternalUrl('javascript:alert(1)')).toBe(false);
  expect(runtime.isInternalUrl('file:///etc/passwd')).toBe(false);
  expect(runtime.isInternalUrl('not a URL')).toBe(false);
});

test('OTA configuration preserves non-blocking boot and native-version compatibility', () => {
  const config = buildConfig(eas.build.production.env);
  expect(new URL(config.updates.url).protocol).toBe('https:');
  expect(config.updates.checkAutomatically).toBe('ON_LOAD');
  expect(config.updates.fallbackToCacheTimeout).toBe(0);
  expect(config.runtimeVersion.policy).toBe('appVersion');
  expect(config.ios.bundleIdentifier).toBe(config.android.package);
});
