import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { marked, type Token, type Tokens } from 'marked';
import type { Plugin } from 'vite';
import type { Change, ChangeType, Inline, Section, Version } from 'virtual:changelog';
import { getBuildInfo, getHistoryInfo, getTagCommit } from './build-info.js';

const VIRTUAL_ID = 'virtual:changelog';
const RESOLVED_ID = '\0' + VIRTUAL_ID;

export const CHANGELOG_PATH = fileURLToPath(new URL('../../CHANGELOG.md', import.meta.url));

const CHANGE_TYPES: readonly ChangeType[] = [
	'feat',
	'fix',
	'rework',
	'perf',
	'security',
	'internal'
];
const EXPECTED_TYPES = `expected one of: ${CHANGE_TYPES.join(', ')}`;

const UNRELEASED = '[Unreleased]';
const VERSION_HEADING = /^(v\d+\.\d+\.\d+) [-–] (\d{4}-\d{2}-\d{2})$/;
const CHANGE_PREFIX = /^([\p{L}\p{N}_-]+):(?:\s+|$)/u;
const HTML_ENTITY = /&(?:#\d+|#x[\da-f]+|[a-z][\da-z]*);/i;

// SvelteKit's client and server builds each load the Vite config, so each has its own copy of this
// module: the flag that makes the release checks warn only once lives on the process.
const RELEASES_CHECKED = Symbol.for('bacache:changelog-releases-checked');
const processState = globalThis as { [RELEASES_CHECKED]?: boolean };

class ChangelogError extends Error {
	readonly line: number;

	constructor(line: number, message: string) {
		super(message);
		this.line = line;
	}
}

/** Pairs each token with the line it starts on. `raw` of the tokens concatenates to their source. */
function* withLines(tokens: Token[], line: number): Generator<[Token, number]> {
	for (const token of tokens) {
		yield [token, line];
		line += token.raw.split('\n').length - 1;
	}
}

function isValidDate(date: string): boolean {
	const parsed = new Date(`${date}T00:00:00Z`);
	return !Number.isNaN(parsed.getTime()) && parsed.toISOString().startsWith(date);
}

function parseInline(tokens: Token[] | undefined, startLine: number): Inline[] {
	const result: Inline[] = [];

	for (const [token, line] of withLines(tokens ?? [], startLine)) {
		switch (token.type) {
			case 'text':
			case 'escape': {
				const entity = token.type === 'text' && HTML_ENTITY.exec(token.text);
				if (entity) {
					throw new ChangelogError(
						line,
						`HTML entity "${entity[0]}" is not supported, write the character itself`
					);
				}
				const last = result.at(-1);
				if (last?.type === 'text') last.text += token.text;
				else result.push({ type: 'text', text: token.text });
				break;
			}
			case 'strong':
			case 'em':
				result.push({ type: token.type, children: parseInline(token.tokens, line) });
				break;
			case 'codespan':
				result.push({ type: 'code', text: token.text });
				break;
			case 'link':
				result.push({ type: 'link', href: token.href, children: parseInline(token.tokens, line) });
				break;
			case 'br':
				result.push({ type: 'br' });
				break;
			default:
				throw new ChangelogError(line, `unsupported inline markdown: ${token.type}`);
		}
	}

	return result;
}

/** Splits a list item into its one line of text and the lists nested in it. */
function parseItem(
	item: Tokens.ListItem,
	itemLine: number
): { content: Inline[]; lists: [Tokens.List, number][] } {
	if (item.task) throw new ChangelogError(itemLine, 'task list items are not supported');

	let content: Inline[] | null = null;
	const lists: [Tokens.List, number][] = [];

	for (const [token, line] of withLines(item.tokens, itemLine)) {
		if (token.type === 'space') continue;

		if ((token.type === 'text' || token.type === 'paragraph') && !content) {
			content = parseInline(token.tokens, line);
		} else if (token.type === 'list' && content) {
			lists.push([token as Tokens.List, line]);
		} else {
			throw new ChangelogError(line, `unsupported content in a list item: ${token.type}`);
		}
	}

	if (!content?.length) throw new ChangelogError(itemLine, 'empty list item');
	return { content, lists };
}

function* listItems(list: Tokens.List, line: number): Generator<[Tokens.ListItem, number]> {
	if (list.ordered) {
		throw new ChangelogError(line, 'numbered lists are not supported, use a bullet list');
	}
	yield* withLines(list.items, line) as Generator<[Tokens.ListItem, number]>;
}

function parseChange(item: Tokens.ListItem, line: number): Change {
	const { content, lists } = parseItem(item, line);

	const first = content[0];
	const prefix = first.type === 'text' ? CHANGE_PREFIX.exec(first.text) : null;
	if (first.type !== 'text' || !prefix) {
		throw new ChangelogError(line, `missing change type prefix "<type>: " (${EXPECTED_TYPES})`);
	}
	const type = CHANGE_TYPES.find((t) => t === prefix[1]);
	if (!type) {
		throw new ChangelogError(line, `unknown change type "${prefix[1]}" (${EXPECTED_TYPES})`);
	}

	first.text = first.text.slice(prefix[0].length);
	if (!first.text) content.shift();
	if (!content.length) throw new ChangelogError(line, `the "${type}" change has no text`);

	const children: Inline[][] = [];
	for (const [list, listLine] of lists) {
		for (const [nested, nestedLine] of listItems(list, listLine)) {
			const parsed = parseItem(nested, nestedLine);
			if (parsed.lists.length) {
				throw new ChangelogError(
					parsed.lists[0][1],
					'only one level of nested bullets is supported'
				);
			}
			children.push(parsed.content);
		}
	}

	return { type, content, children };
}

function parseVersionHeading(text: string, line: number, previous: Version[]): Version {
	const version: Version = {
		version: 'Unreleased',
		date: null,
		unreleased: true,
		commit: null,
		summary: null,
		sections: []
	};

	if (text === UNRELEASED) {
		if (previous.length) {
			throw new ChangelogError(line, `"${UNRELEASED}" must come before all versions`);
		}
		return version;
	}

	const match = VERSION_HEADING.exec(text);
	if (!match) {
		throw new ChangelogError(
			line,
			`malformed version heading "${text}" (expected "## v<MAJOR>.<MINOR>.<PATCH> - <YYYY-MM-DD>" or "## ${UNRELEASED}")`
		);
	}
	const [, name, date] = match;
	if (!isValidDate(date)) throw new ChangelogError(line, `invalid date "${date}"`);
	if (previous.some((v) => v.version === name)) {
		throw new ChangelogError(line, `duplicate version ${name}`);
	}

	return { ...version, version: name, date, unreleased: false };
}

function parseSummary(quote: Tokens.Blockquote, quoteLine: number): Inline[] {
	let summary: Inline[] | null = null;

	for (const [token, line] of withLines(quote.tokens, quoteLine)) {
		if (token.type === 'space') continue;
		if (token.type !== 'paragraph' || summary) {
			throw new ChangelogError(line, 'the summary blockquote must be a single paragraph');
		}
		summary = parseInline(token.tokens, line);
	}

	if (!summary) throw new ChangelogError(quoteLine, 'empty summary blockquote');
	return summary;
}

function parseChangelog(source: string): Version[] {
	const versions: Version[] = [];
	let section: Section | null = null;
	let summaryAllowed = false;

	const tokens = marked.lexer(source.replace(/^\uFEFF/, ''));
	const title = tokens[0];
	if (title?.type !== 'heading' || title.depth !== 1 || title.text !== 'Changelog') {
		throw new ChangelogError(1, 'the first line must be "# Changelog"');
	}

	for (const [token, line] of withLines(tokens, 1)) {
		if (token === title || token.type === 'space') continue;

		if (token.type === 'heading' && token.depth === 2) {
			versions.push(parseVersionHeading(token.text, line, versions));
			section = null;
			summaryAllowed = true;
			continue;
		}

		const version = versions.at(-1);
		if (token.type === 'heading' && token.depth !== 3) {
			throw new ChangelogError(line, `unsupported heading level ${token.depth}`);
		}
		if (!version) {
			throw new ChangelogError(line, `unexpected ${token.type} before the first version heading`);
		}

		switch (token.type) {
			case 'heading':
				section = { title: parseInline(token.tokens, line), changes: [] };
				version.sections.push(section);
				break;
			case 'blockquote':
				if (!summaryAllowed) {
					throw new ChangelogError(
						line,
						'a blockquote is only allowed once, directly under the version heading'
					);
				}
				version.summary = parseSummary(token as Tokens.Blockquote, line);
				break;
			case 'list':
				if (!section) {
					section = { title: null, changes: [] };
					version.sections.push(section);
				}
				for (const [item, itemLine] of listItems(token as Tokens.List, line)) {
					section.changes.push(parseChange(item, itemLine));
				}
				break;
			default:
				throw new ChangelogError(line, `unsupported markdown: ${token.type}`);
		}
		summaryAllowed = false;
	}

	return versions;
}

/** Compares the released versions (with their tag commits filled in) with the git tags. */
function checkReleases(versions: Version[]): string[] {
	const { tag, commit } = getBuildInfo();
	const history = getHistoryInfo();
	// git can't be read: build-info.js has warned already
	if (commit === 'unknown' || !history) return [];

	const warnings: string[] = [];
	const latest = versions[0]?.version;
	if (tag && /^v\d+\.\d+\.\d+$/.test(tag) && tag !== latest) {
		warnings.push(
			`HEAD is tagged ${tag} but the latest version in CHANGELOG.md is ${latest ?? 'missing'}`
		);
	}

	if (history.shallow) {
		warnings.push(
			'the git clone is shallow: versions in CHANGELOG.md may lack their commit links (fetch the full history and the tags)'
		);
		return warnings;
	}

	// Versions released before the git history starts can't have a tag.
	const untagged = versions.filter(
		(v) => !v.commit && !(history.historyStart && v.date! < history.historyStart)
	);
	if (untagged.length) {
		warnings.push(
			`versions in CHANGELOG.md without a git tag, shown without a commit link: ${untagged.map((v) => v.version).join(', ')}`
		);
	}

	const missing = history.releaseTags.filter((t) => !versions.some((v) => v.version === t));
	if (missing.length) {
		warnings.push(`git tags without a version in CHANGELOG.md: ${missing.join(', ')}`);
	}

	return warnings;
}

/** Serves the parsed and validated `CHANGELOG.md` as the module `virtual:changelog`. */
export function changelog(): Plugin {
	let isBuild = false;

	return {
		name: 'bacache:changelog',

		configResolved(config) {
			isBuild = config.command === 'build';
		},

		resolveId(id) {
			if (id === VIRTUAL_ID) return RESOLVED_ID;
		},

		load(id) {
			if (id !== RESOLVED_ID) return;
			this.addWatchFile(CHANGELOG_PATH);

			let versions: Version[];
			try {
				versions = parseChangelog(readFileSync(CHANGELOG_PATH, 'utf8'));
			} catch (e) {
				if (e instanceof ChangelogError) this.error(`CHANGELOG.md:${e.line}: ${e.message}`);
				throw e;
			}

			for (const version of versions) {
				if (!version.unreleased) version.commit = getTagCommit(version.version);
			}

			if (isBuild) {
				versions = versions.filter((v) => !v.unreleased);

				if (!processState[RELEASES_CHECKED]) {
					for (const warning of checkReleases(versions)) this.warn(warning);
				}
				processState[RELEASES_CHECKED] = true;
			}

			return `export default ${JSON.stringify(versions)};`;
		}
	};
}
