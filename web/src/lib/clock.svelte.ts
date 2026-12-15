import dayjs from '$lib/dayjs';
import { on } from 'svelte/events';
import { createSubscriber } from 'svelte/reactivity';

const TICK_MS = 30_000;

let current = dayjs();

const subscribe = createSubscriber((update) => {
	function refresh() {
		current = dayjs();
		update();
	}

	// The value may be old if nothing was subscribed for a while.
	current = dayjs();
	const interval = setInterval(refresh, TICK_MS);
	const off = on(document, 'visibilitychange', () => {
		if (document.visibilityState === 'visible') refresh();
	});

	return () => {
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
		subscribe();
		return current;
	}
};
