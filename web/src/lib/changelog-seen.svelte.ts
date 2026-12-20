import changelog from 'virtual:changelog';

/** The latest version whose changelog the user has opened. */
const SEEN_KEY = 'v';
/** The latest version a "what's new" toast was shown for. */
const TOAST_KEY = 'v-toast';

/** The first released version in the changelog. */
export const latestVersion = changelog.find((v) => !v.unreleased)?.version ?? null;

let unseen = $state(false);

export const changelogSeen = {
	/** Whether there is a version whose changelog the user hasn't opened yet. */
	get unseen(): boolean {
		return unseen;
	}
};

/**
 * Compares the stored versions with the latest one. Call once on app start.
 *
 * @returns whether to show the "what's new" toast; true only once per version
 */
export function initChangelogSeen(): boolean {
	if (!latestVersion) return false;

	const seen = localStorage.getItem(SEEN_KEY);
	if (seen === null) {
		// a new user: nothing is new for them
		localStorage.setItem(SEEN_KEY, latestVersion);
		localStorage.setItem(TOAST_KEY, latestVersion);
		return false;
	}

	unseen = seen !== latestVersion;
	if (!unseen || localStorage.getItem(TOAST_KEY) === latestVersion) return false;

	localStorage.setItem(TOAST_KEY, latestVersion);
	return true;
}

/** Call when the user opens the changelog. */
export function markChangelogSeen() {
	if (latestVersion) localStorage.setItem(SEEN_KEY, latestVersion);
	unseen = false;
}
