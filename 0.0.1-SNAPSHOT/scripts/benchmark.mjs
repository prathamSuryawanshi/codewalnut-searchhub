import os from "node:os";

const baseUrl = process.env.SEARCHHUB_URL ?? "http://localhost:8080";
const authUrl = process.env.SEARCHHUB_AUTH_URL ?? "http://localhost:8081";
const username = process.env.SEARCHHUB_USER ?? "viewer";
const password = process.env.SEARCHHUB_PASSWORD ?? "ViewerDemo123!";
const runs = Number.parseInt(process.env.SEARCHHUB_RUNS ?? "60", 10);
const warmupRuns = Number.parseInt(process.env.SEARCHHUB_WARMUP ?? "5", 10);

if (!Number.isInteger(runs) || runs < 1 || !Number.isInteger(warmupRuns) || warmupRuns < 0) {
  throw new Error("SEARCHHUB_RUNS must be positive and SEARCHHUB_WARMUP must be nonnegative");
}

const login = await fetch(`${authUrl}/api/auth/login`, {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ username, password }),
});
if (!login.ok) {
  throw new Error(`Login failed with HTTP ${login.status}`);
}
const { accessToken } = await login.json();
const durations = [];
let seedSize;

for (let run = 0; run < warmupRuns + runs; run += 1) {
  const started = performance.now();
  const response = await fetch(`${baseUrl}/api/products/search?page=0&size=20`, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!response.ok) {
    throw new Error(`Search ${run + 1} failed with HTTP ${response.status}`);
  }
  const result = await response.json();
  seedSize = result.total;
  if (run >= warmupRuns) {
    durations.push(performance.now() - started);
  }
}

durations.sort((left, right) => left - right);
const percentile = (fraction) => durations[Math.ceil(fraction * durations.length) - 1];
console.log(JSON.stringify({
  machine: `${os.type()} ${os.release()} ${process.arch}; ${os.cpus()[0]?.model ?? "unknown CPU"}; ${os.cpus().length} logical CPUs`,
  expectedFixtureSeedSize: 50007,
  activeProductsMatchedByBroadQuery: seedSize,
  sequentialRuns: runs,
  p50Ms: Number(percentile(0.5).toFixed(2)),
  p95Ms: Number(percentile(0.95).toFixed(2)),
  maxMs: Number(durations.at(-1).toFixed(2)),
}, null, 2));

