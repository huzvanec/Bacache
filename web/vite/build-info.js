import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

// Plain JavaScript: svelte.config.js imports it too and Node loads that file without a TypeScript loader.

/** @typedef {{ branch: string; commit: string; tag: string | null; dirty: boolean }} BuildInfo */

const REPO_ROOT = fileURLToPath(new URL('../..', import.meta.url));

/** @type {BuildInfo | undefined} */
let cached;

/** @param {string[]} args */
function git(...args) {
	return execFileSync('git', args, {
		cwd: REPO_ROOT,
		encoding: 'utf8',
		stdio: ['ignore', 'pipe', 'ignore']
	}).trim();
}

/** @returns {string | null} */
function readTag() {
	try {
		return git('describe', '--tags', '--exact-match', 'HEAD');
	} catch {
		return null; // not tagged
	}
}

/** @returns {BuildInfo} */
function readBuildInfo() {
	try {
		const commit = git('rev-parse', '--short', 'HEAD');
		let branch = git('rev-parse', '--abbrev-ref', 'HEAD');
		// detached HEAD, e.g. in CI
		if (branch === 'HEAD') branch = process.env.GITHUB_REF_NAME || branch;

		return { branch, commit, tag: readTag(), dirty: git('status', '--porcelain') !== '' };
	} catch (e) {
		console.warn(
			`Could not read the build info from git, using "unknown": ${e instanceof Error ? e.message : e}`
		);
		return { branch: 'unknown', commit: 'unknown', tag: null, dirty: false };
	}
}

/**
 * Which commit is being built. Read from git once per process.
 *
 * @returns {BuildInfo}
 */
export function getBuildInfo() {
	return (cached ??= readBuildInfo());
}

/**
 * The version SvelteKit uses to detect a new build. Clean builds of one commit share it; builds that
 * the commit doesn't identify (dirty, or no git) get a timestamp.
 *
 * @returns {string}
 */
export function getBuildVersion() {
	const { commit, dirty } = getBuildInfo();
	if (dirty) return `${commit}-dirty-${Date.now()}`;
	if (commit === 'unknown') return `${commit}-${Date.now()}`;
	return commit;
}
