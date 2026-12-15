import dayjs from '$lib/dayjs';
import { on } from 'svelte/events';
import { createSubscriber } from 'svelte/reactivity';

const TICK_MS = 30_000;

let current = dayjs();
let subscribed = false;

const subscribe = createSubscriber((update) => {
	function refresh() {
		current = dayjs();
		update();
	}

	subscribed = true;
	const interval = setInterval(refresh, TICK_MS);
	const off = on(document, 'visibilitychange', () => {
		if (document.visibilityState === 'visible') refresh();
	});

	return () => {
		subscribed = false;
		clearInterval(interval);
		off();
	};
});

/**
 * Shared reactive "now". Reading `clock.now` in an effect, derived or template subscribes to it:
 * it updates every 30 s and immediately when the tab becomes visible again.
 */
export const clock = {
	get now(): dayjs.Dayjs {
		if (!$effect.tracking()) return dayjs();
		// `start` above runs only after this read, so refresh a value that may be old when nothing
		// was subscribed for a while (e.g. after returning from another page).
		if (!subscribed) current = dayjs();
		subscribe();
		return current;
	}
};
