#!/usr/bin/env node
// Local development Postgres in podman. Cross-platform (Linux, macOS, Windows with `podman machine`), no dependencies.
// Reads POSTGRES_PORT, POSTGRES_DB, POSTGRES_USER and POSTGRES_PASSWORD from ../.env (the same file ./gradlew run uses).
//
// Usage: node db/dev-db.mjs <command>
//   up      create and start the container (or start the existing one)
//   down    stop the container (data stays)
//   psql    open psql in the container
//   logs    follow the container logs
//   status  show the container state
//   rm      remove the container (data in db/postgres_data stays)
//   reset   remove the container AND all data in db/postgres_data

import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, rmSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { createInterface } from 'node:readline/promises';
import { fileURLToPath } from 'node:url';

const DIR = dirname(fileURLToPath(import.meta.url));
const ENV_FILE = join(DIR, '..', '.env');
const DATA_DIR = join(DIR, 'postgres_data');
const NAME = 'bacache-dev-postgres';
const IMAGE = 'docker.io/library/postgres:18';
const IS_LINUX = process.platform === 'linux';

function fail(message) {
	console.error(`dev-db: ${message}`);
	process.exit(1);
}

// Reads .env as plain KEY=VALUE lines; it isn't valid shell (e.g. unquoted values with spaces), so it's never executed.
function readEnv() {
	if (!existsSync(ENV_FILE)) fail(`${ENV_FILE} not found (copy .env.dev.example to .env)`);
	const env = {};
	for (const line of readFileSync(ENV_FILE, 'utf8').split(/\r?\n/)) {
		const match = line.match(/^([A-Za-z_][A-Za-z0-9_]*)=(.*)$/);
		if (!match) continue;
		let value = match[2].trim();
		if (/^(['"]).*\1$/.test(value)) value = value.slice(1, -1);
		env[match[1]] = value;
	}
	return env;
}

function envGet(env, key) {
	const value = env[key];
	if (!value) fail(`${key} is missing in ${ENV_FILE}`);
	return value;
}

// Every podman command is printed dimmed before it runs, so it's clear what the script does.
// Colors are off when stderr isn't a terminal or NO_COLOR is set. The password value is masked.
const USE_COLOR = process.stderr.isTTY && !process.env.NO_COLOR;
const SECRET_ENV = /^(POSTGRES_PASSWORD=).+$/;

function shellQuote(arg) {
	return /^[\w@%+=:,./-]+$/.test(arg) ? arg : `'${arg.replaceAll("'", `'\\''`)}'`;
}

function printCommand(args) {
	const line = ['$ podman', ...args.map((arg) => shellQuote(arg.replace(SECRET_ENV, '$1***')))].join(' ');
	console.error(USE_COLOR ? `\x1b[2m${line}\x1b[0m` : line);
}

function podman(args, { inherit = true, allowFail = false, quiet = false } = {}) {
	if (!quiet) printCommand(args);
	const result = spawnSync('podman', args, {
		stdio: inherit ? 'inherit' : 'pipe',
		encoding: 'utf8'
	});
	if (result.error) fail(`can't run podman: ${result.error.message}`);
	if (result.status !== 0 && !allowFail) fail(`podman ${args[0]} failed (exit ${result.status})`);
	return result;
}

const exists = () =>
	podman(['container', 'exists', NAME], { inherit: false, allowFail: true }).status === 0;

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function up() {
	const env = readEnv();
	const user = envGet(env, 'POSTGRES_USER');
	const port = envGet(env, 'POSTGRES_PORT');

	if (exists()) {
		podman(['start', NAME], { inherit: false });
	} else {
		mkdirSync(DATA_DIR, { recursive: true });
		// Linux (rootless): :Z = private SELinux label, :U = chown the bind mount to the container's postgres user.
		// podman machine (macOS/Windows) handles ownership itself and doesn't support these options reliably.
		const mount = `${DATA_DIR}:/var/lib/postgresql${IS_LINUX ? ':Z,U' : ''}`;
		podman(
			[
				'run', '-d', '--name', NAME,
				'-p', `127.0.0.1:${port}:5432`,
				'-e', `POSTGRES_USER=${user}`,
				'-e', `POSTGRES_PASSWORD=${envGet(env, 'POSTGRES_PASSWORD')}`,
				'-e', `POSTGRES_DB=${envGet(env, 'POSTGRES_DB')}`,
				'-v', mount,
				IMAGE
			],
			{ inherit: false }
		);
	}

	// the readiness check is printed once, not on every retry
	const readyArgs = ['exec', NAME, 'pg_isready', '-q', '-U', user];
	printCommand(readyArgs);
	process.stdout.write('dev-db: waiting for postgres');
	for (let i = 0; i < 30; i++) {
		const ready = podman(readyArgs, { inherit: false, allowFail: true, quiet: true });
		if (ready.status === 0) {
			console.log(` – ready on 127.0.0.1:${port}`);
			return;
		}
		process.stdout.write('.');
		await sleep(1000);
	}
	console.log();
	fail('postgres did not become ready, see: node db/dev-db.mjs logs');
}

async function reset() {
	const rl = createInterface({ input: process.stdin, output: process.stdout });
	const answer = await rl.question(`dev-db: delete the container and ALL data in ${DATA_DIR}? [y/N] `);
	rl.close();
	if (answer.trim().toLowerCase() !== 'y') fail('aborted');

	if (exists()) podman(['rm', '-f', NAME], { inherit: false });
	if (existsSync(DATA_DIR)) {
		// On rootless Linux the files belong to the container's user (subuid): delete them inside the user namespace.
		if (IS_LINUX) podman(['unshare', 'rm', '-rf', DATA_DIR]);
		else rmSync(DATA_DIR, { recursive: true, force: true });
	}
	console.log('dev-db: reset done');
}

function usage() {
	const text = readFileSync(fileURLToPath(import.meta.url), 'utf8')
		.split('\n')
		.slice(1, 13)
		.map((line) => line.replace(/^\/\/ ?/, ''))
		.join('\n');
	console.log(text);
	process.exit(1);
}

const command = process.argv[2];
switch (command) {
	case 'up':
		await up();
		break;
	case 'down':
		if (exists()) podman(['stop', NAME], { inherit: false });
		console.log('dev-db: stopped');
		break;
	case 'psql': {
		const env = readEnv();
		podman(['exec', '-it', NAME, 'psql', '-U', envGet(env, 'POSTGRES_USER'), '-d', envGet(env, 'POSTGRES_DB')], {
			allowFail: true
		});
		break;
	}
	case 'logs':
		podman(['logs', '-f', NAME], { allowFail: true });
		break;
	case 'status':
		if (exists()) podman(['ps', '-a', '--filter', `name=^${NAME}$`, '--format', '{{.Names}}: {{.Status}}']);
		else console.log('dev-db: no container');
		break;
	case 'rm':
		if (exists()) podman(['rm', '-f', NAME], { inherit: false });
		console.log('dev-db: container removed, data kept');
		break;
	case 'reset':
		await reset();
		break;
	default:
		usage();
}
