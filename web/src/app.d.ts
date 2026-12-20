// See https://svelte.dev/docs/kit/types#app.d.ts
// for information about these interfaces

// No top-level import / export: `declare module` below only declares a new module in a global script file.
declare namespace App {
	// interface Error {}
	// interface Locals {}
	// interface PageData {}
	// interface PageState {}
	// interface Platform {}
}

/** Filled in by `vite.config.ts` from `vite/build-info.js`. */
declare const __BUILD_INFO__: {
	branch: string;
	commit: string;
	tag: string | null;
	dirty: boolean;
};

/** `CHANGELOG.md` parsed by `vite/changelog.ts`. */
declare module 'virtual:changelog' {
	export type ChangeType = 'feat' | 'fix' | 'rework' | 'perf' | 'security' | 'internal';
	export type Inline =
		| { type: 'text'; text: string }
		| { type: 'strong' | 'em'; children: Inline[] }
		| { type: 'code'; text: string }
		| { type: 'link'; href: string; children: Inline[] }
		| { type: 'br' };
	export interface Change {
		type: ChangeType;
		content: Inline[];
		/** nested bullets, one level */
		children: Inline[][];
	}
	export interface Section {
		title: Inline[] | null;
		changes: Change[];
	}
	export interface Version {
		/** `v2.2.0`, the same as the git tag; `Unreleased` for the dev-only unreleased version */
		version: string;
		date: string | null;
		unreleased: boolean;
		/** full hash of the commit the version's git tag points to; null without a tag */
		commit: string | null;
		summary: Inline[] | null;
		sections: Section[];
	}
	/** in file order */
	const changelog: Version[];
	export default changelog;
}
