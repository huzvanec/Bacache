import { PUBLIC_API_URL } from '$env/static/public';
import type { Timetable } from '$types/timetable';
import ky, { type AfterResponseState } from 'ky';

export const api = ky
	.create({
		prefix: PUBLIC_API_URL,
		timeout: 60000,
		retry: {
			limit: 2,
			methods: ['get', 'put', 'delete']
		},
		credentials: 'include'
	})
	.extend({
		hooks: {
			beforeRequest: [
				// async (state) => {
				// 	const cookie = await cookieStore.get('cf_turnstile');
				// 	console.log('attaching');
				// 	if (cookie?.value) {
				// 		console.log('attaching');
				// 		state.request.headers.set('X-Turnstile-Token', cookie.value);
				// 	}
				// }
			],
			afterResponse: [
				async (state: AfterResponseState) => {
					if (state.response.status === 401) {
						await deleteSessionCookies();
						console.warn('deleted auth cookie');
					}
				}
			]
		}
	});

export async function canConnectToServer(): Promise<boolean> {
	try {
		await api.get('/');
		return true;
	} catch (error) {
		console.error(error);
		return false;
	}
}

export async function isAuthenticated(): Promise<boolean> {
	const cookie = await cookieStore.get('authenticated');
	if (cookie?.value !== 'true') return false;
	try {
		await api.get('/auth/test');
		return true;
	} catch (error) {
		console.error(error);
		return false;
	}
}

export async function fetchClassActualTimetable(
	classUuid: string,
	date: {
		year: number;
		month: number;
		dayInWeek: number;
	}
): Promise<Timetable | null> {
	try {
		return await api
			.get(
				`/classes/${classUuid}/timetable/actual/${date.year}-${String(date.month).padStart(2, '0')}-${String(date.dayInWeek).padStart(2, '0')}`
			)
			.json<Timetable>();
	} catch (error) {
		console.error(error);
		return null;
	}
}

export async function deleteSessionCookies() {
	await cookieStore.delete('authenticated');
}

export async function logOut() {
	await api.get('/auth/logout');
	await deleteSessionCookies();
	location.href = '/';
}
