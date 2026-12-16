// Runs the compiled Kotlin/Wasm tests in Node.js.
//
// The Kotlin Toolchain has no test runner for wasmWasi, and its browser runner for wasmJs
// stops after 30 seconds, which is not enough for the high-precision tests.
//
// Usage: node .github/run-wasm-tests.mjs <wasmJs|wasmWasi>...
// Build the tests first: ./kotlin build --platform wasmJs --platform wasmWasi
import { spawnSync } from 'node:child_process';
import { globSync } from 'node:fs';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';

const platforms = process.argv.slice(2);
if (platforms.length === 0) {
    console.error('Specify at least one platform: wasmJs, wasmWasi');
    process.exit(2);
}

let success = true;
for (const platform of platforms) {
    const modules = globSync(`build/artifacts/CompiledWebArtifact/*${platform}Testdebug/kotlin-output/*_test.mjs`);
    if (modules.length !== 1) {
        console.error(`${platform}: expected one compiled test module, found ${modules.length}`);
        success = false;
        continue;
    }
    const url = JSON.stringify(pathToFileURL(resolve(modules[0])).href);
    const { status, signal, stdout, stderr } = spawnSync(
        process.execPath,
        ['--no-warnings', '--input-type=module', '--eval', `(await import(${url})).startUnitTests()`],
        { encoding: 'utf8', maxBuffer: 1 << 28 },
    );
    const count = (event) => stdout.split('\n').filter((line) => line.startsWith(`##teamcity[${event} `)).length;
    const started = count('testStarted');
    const finished = count('testFinished');
    const failed = count('testFailed');
    console.log(`${platform}: ${started} started, ${finished} finished, ${failed} failed`);
    // The test process exits with 0 even if tests fail, so its output has to be checked as well
    if (status !== 0 || started === 0 || finished !== started || failed > 0) {
        console.log(stdout);
        console.error(stderr);
        console.error(`${platform}: tests failed (exit code ${status}, signal ${signal})`);
        success = false;
    }
}
process.exit(success ? 0 : 1);
