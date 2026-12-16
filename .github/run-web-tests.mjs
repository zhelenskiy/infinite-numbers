// Runs the compiled Kotlin/JS and Kotlin/Wasm tests in Node.js.
//
// The Kotlin Toolchain has no test runner for js and wasmWasi, and its browser runner for wasmJs
// stops after 30 seconds, which is not enough for the high-precision tests.
//
// Usage: node .github/run-web-tests.mjs <js|wasmJs|wasmWasi>...
// Build the tests first:
//   ./kotlin build --platform wasmJs --platform wasmWasi
//   ./kotlin task :infinite-numbers:linkJsTest
import { spawnSync } from 'node:child_process';
import { globSync } from 'node:fs';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';

// kotlin.test for JS reports to the describe/it functions of a test framework. This is a minimal one
// that prints the same events as the Wasm tests do.
const jsFramework = `
    const tests = [];
    globalThis.describe = (name, body) => body();
    globalThis.it = (name, body) => tests.push([name, body]);
    globalThis.xdescribe = globalThis.xit = () => {};
    const finish = async () => {
        for (const [name, body] of tests) {
            console.log("##teamcity[testStarted name='" + name + "']");
            try {
                await body();
            } catch (e) {
                console.log("##teamcity[testFailed name='" + name + "']");
                console.error(name, e);
            }
            console.log("##teamcity[testFinished name='" + name + "']");
        }
    };
`;

const platforms = process.argv.slice(2);
if (platforms.length === 0) {
    console.error('Specify at least one platform: js, wasmJs, wasmWasi');
    process.exit(2);
}

let success = true;
for (const platform of platforms) {
    const modules = globSync(`build/artifacts/CompiledWebArtifact/*${platform}Test{debug,release}/kotlin-output/*_test.mjs`)
        .filter((path) => path.includes(`${platform}Test`)); // globs ignore case on macOS, so js would match wasmJs
    if (modules.length !== 1) {
        console.error(`${platform}: expected one compiled test module, found ${modules.length}`);
        success = false;
        continue;
    }
    const url = JSON.stringify(pathToFileURL(resolve(modules[0])).href);
    const code = platform === 'js'
        ? `${jsFramework} await import(${url}); await finish();`
        : `(await import(${url})).startUnitTests();`;
    const { status, signal, stdout, stderr } = spawnSync(
        process.execPath,
        ['--no-warnings', '--input-type=module', '--eval', code],
        { encoding: 'utf8', maxBuffer: 1 << 28 },
    );
    const count = (event) => stdout.split('\n').filter((line) => line.startsWith(`##teamcity[${event} `)).length;
    const started = count('testStarted');
    const finished = count('testFinished');
    const failed = count('testFailed');
    console.log(`${platform}: ${started} started, ${finished} finished, ${failed} failed`);
    // The test process may exit with 0 even if tests fail, so its output has to be checked as well
    if (status !== 0 || started === 0 || finished !== started || failed > 0) {
        console.log(stdout);
        console.error(stderr);
        console.error(`${platform}: tests failed (exit code ${status}, signal ${signal})`);
        success = false;
    }
}
process.exit(success ? 0 : 1);
