/**
 * Synchronous cookie access over `document.cookie`. Unlike the Cookie Store API it also works
 * outside secure contexts and in older browsers.
 */

export interface CookieOptions {
	/** Without one the cookie is a session cookie. */
	expires?: Date;
	/** Without one the cookie is host-only. */
	domain?: string;
	/** Defaults to `/`. */
	path?: string;
}

/** Value of the cookie `name`, or `null` when there is none. */
export function getCookie(name: string): string | null {
	for (const pair of document.cookie.split(';')) {
		const separator = pair.indexOf('=');
		if (separator === -1) continue;
		if (decode(pair.slice(0, separator).trim()) !== name) continue;
		return decode(pair.slice(separator + 1).trim());
	}
	return null;
}

export function setCookie(name: string, value: string, opts: CookieOptions = {}): void {
	const attributes = [`${encodeURIComponent(name)}=${encodeURIComponent(value)}`];
	attributes.push(`path=${opts.path ?? '/'}`);
	if (opts.domain) attributes.push(`domain=${opts.domain}`);
	if (opts.expires) attributes.push(`expires=${opts.expires.toUTCString()}`);
	if (location.protocol === 'https:') attributes.push('secure');
	document.cookie = attributes.join('; ');
}

/**
 * Removes the cookie `name`. A cookie is only removed with the same `domain` and `path` it was set
 * with; a host-only cookie and one with a `domain` are different cookies.
 */
export function deleteCookie(name: string, opts: Omit<CookieOptions, 'expires'> = {}): void {
	setCookie(name, '', { ...opts, expires: new Date(0) });
}

function decode(text: string): string {
	try {
		return decodeURIComponent(text);
	} catch {
		return text;
	}
}
