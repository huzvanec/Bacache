const RETURN_URL_KEY = 'return-url';

export function redirectToReturnUrlSafely() {
	redirectToUrlSafely(_getRawReturnUrl());
	deleteReturnUrl();
}

export function deleteReturnUrl() {
	localStorage.removeItem(RETURN_URL_KEY);
}

export function redirectToUrlSafely(url: string) {
	window.location.href = asSafeReturnUrl(url);
}

export function getSafeReturnUrl() {
	return asSafeReturnUrl(_getRawReturnUrl());
}

function _getRawReturnUrl() {
	return localStorage.getItem(RETURN_URL_KEY) ?? '/';
}

function _storeReturnUrlUnsafe(safe: string) {
	localStorage.setItem(RETURN_URL_KEY, safe);
}

export function storeReturnUrlSafely(raw: string) {
	_storeReturnUrlUnsafe(asSafeReturnUrl(raw));
}

export function asSafeReturnUrl(raw: string | null): string {
	if (!raw) return '/';

	try {
		const url = new URL(raw, window.location.origin);

		if (url.origin !== window.location.origin) return '/';

		return url.pathname + url.search + url.hash;
	} catch {
		return '/';
	}
}
