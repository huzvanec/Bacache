<script lang="ts" module>
	import { zkratkaDne } from '$lib/czech';
	import { portal } from '$lib/portal';
	import { cn } from '$lib/utils';
	import dayjs from 'dayjs';
	import { tick } from 'svelte';

	export interface DayEventProps {
		day: Day;
	}

	// Same geometry and animation as a lesson (see lesson.svelte). No hover scale: the pill spans
	// the whole day, so scaling it would push it out of the grid.
	const VERTICAL_MARGIN = 2; // px
	const DETAIL_DURATION = 300; // ms
</script>

<script lang="ts">
	import { XIcon } from '@lucide/svelte';
	import Button from '../ui/button/button.svelte';
	import type { Day } from '$types/timetable';

	const { day }: DayEventProps = $props();

	const dateJs = $derived(dayjs(day.date));

	let ref = $state<HTMLButtonElement>(null!);
	let preOpen = $state<{ x: number; y: number; w: number; h: number } | null>(null);
	let openStart = $state<boolean>(false);
	let openFinish = $state<boolean>(false);

	async function openDetail() {
		if (preOpen || openStart || openFinish) return;

		const rect = ref.getBoundingClientRect();
		preOpen = {
			x: rect.x,
			y: rect.y,
			w: rect.width,
			h: rect.height
		};
		await tick();
		requestAnimationFrame(() => {
			openStart = true;
			setTimeout(() => {
				openFinish = true;
			}, DETAIL_DURATION);
		});
	}

	async function closeDetail() {
		if (!preOpen || !openStart || !openFinish) return;

		openFinish = false;
		openStart = false;
		await tick();
		setTimeout(() => {
			preOpen = null;
		}, DETAIL_DURATION);
	}

	function handleKeydown(e: KeyboardEvent) {
		if (e.key !== 'Escape') return;
		closeDetail();
	}
</script>

<svelte:window onkeydown={handleKeydown} />

<div
	use:portal
	onclick={closeDetail}
	role="presentation"
	class={cn(
		'fixed top-0 left-0 z-40 size-full bg-secondary/10 opacity-0 backdrop-blur-lg ease-[cubic-bezier(0.2,0.8,0.2,1)]',
		openStart && 'opacity-100',
		preOpen || 'pointer-events-none'
	)}
	style="transition-duration: {DETAIL_DURATION}ms;"
></div>

{#if preOpen}
	<div
		use:portal
		class={cn(
			'fixed z-50 rounded-lg border-2 border-foreground bg-purple-950/90 transition-all ease-[cubic-bezier(0.2,0.8,0.2,1)]',
			openStart && 'top-1/2! left-1/2! h-80! min-h-80! w-1/2! max-w-150! min-w-80! -translate-1/2'
		)}
		style:transition-duration="{DETAIL_DURATION}ms"
		style:left="{preOpen.x}px"
		style:top="{preOpen.y}px"
		style:width="{preOpen.w}px"
		style:min-width="{preOpen.w}px"
		style:max-width="{preOpen.w}px"
		style:height="{preOpen.h}px"
		style:min-height="{preOpen.h}px"
		style:max-height="{preOpen.h}px"
	>
		<div
			class={cn(
				'relative flex size-full flex-col items-center justify-center gap-4 px-8 opacity-0 transition-opacity duration-100',
				openFinish && 'opacity-100'
			)}
		>
			<Button class="absolute top-1 right-1" size="icon-lg" variant="ghost" onclick={closeDetail}>
				<XIcon />
			</Button>
			<div class="flex flex-col text-center">
				<h1 class="text-xl font-black lg:text-3xl">{day.day_description}</h1>
				<h2 class="text-sm font-semibold lg:text-xl">
					{zkratkaDne(day.day_of_week)}
					{dateJs.date()}.{dateJs.month() + 1}.
				</h2>
			</div>
		</div>
	</div>
{:else if !openStart && !openFinish}
	<button
		type="button"
		bind:this={ref}
		onclick={openDetail}
		aria-label="{day.day_description}, {zkratkaDne(
			day.day_of_week
		)} {dateJs.date()}.{dateJs.month() + 1}."
		class="absolute inset-x-0 z-10 flex cursor-pointer items-center justify-start overflow-hidden rounded-lg border-2 border-foreground bg-purple-950/80 px-4 hover:bg-purple-900/80 hover:shadow-lg focus-visible:z-20 focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:outline-none"
		style:top="{VERTICAL_MARGIN}px"
		style:bottom="{VERTICAL_MARGIN}px"
	>
		<span class="truncate font-bold lg:text-lg">{day.day_description}</span>
	</button>
{/if}
