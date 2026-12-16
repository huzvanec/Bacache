<script lang="ts" module>
	import { cn } from '$lib/utils';

	export interface LessonStackProps {
		/** One time window of `Day.lessons`: parallel rows of lessons in sequence. Each row is one card. */
		parallelGroups: Lesson[][];
		day: Day;
		timetable: Timetable;
		timetableType: TimetableType;
	}

	// Same vertical margin as a lesson (see lesson.svelte).
	const VERTICAL_MARGIN = 2; // px
	// Offset of each card behind the front one, up and to the right.
	const PILE_OFFSET = 4; // px
	// Cards behind the front one that are drawn; deeper ones are invisible.
	const VISIBLE_BACK_CARDS = 2;
	const CYCLE_DURATION = 250; // ms
	// A vertical swipe at least this long (and longer than it is wide) cycles the deck.
	const SWIPE_MIN_PX = 30;
	// Gap between the deck and the pager pill on its right.
	const PILL_GAP = 2; // px
</script>

<script lang="ts">
	import { ChevronDownIcon, ChevronUpIcon } from '@lucide/svelte';
	import { tick } from 'svelte';
	import LessonTile from '../lesson/lesson.svelte';
	import type { Day, Lesson, Timetable } from '$types/timetable';
	import type { TimetableType } from '../../../routes/timetable/+page.svelte';

	const { parallelGroups, day, timetable, timetableType }: LessonStackProps = $props();

	// Index of the front row; overridden by cycling, back to the first row when the timetable changes.
	let current = $derived.by<number>(() => {
		void parallelGroups;
		return 0;
	});
	const total = $derived(parallelGroups.length);

	const lessons = $derived(parallelGroups.flat());
	const start = $derived(
		lessons.reduce((min, l) => (l.start.seconds < min.seconds ? l.start : min), lessons[0]!.start)
	);
	const end = $derived(
		lessons.reduce((max, l) => (l.end.seconds > max.seconds ? l.end : max), lessons[0]!.end)
	);

	const dayStart = $derived(timetable.earliest_start?.seconds ?? 0);
	const maxDaySeconds = $derived((timetable.latest_end?.seconds ?? 0) - dayStart);
	const windowSeconds = $derived(end.seconds - start.seconds);
	const leftPercentage = $derived(((start.seconds - dayStart) / maxDaySeconds) * 100);
	const widthPercentage = $derived((windowSeconds / maxDaySeconds) * 100);
	// The lessons of a card are positioned exactly like normal lessons, relative to the whole
	// lessons area: their layer stretches from the window out to the lessons area's edges.
	const areaLeftPercentage = $derived((-(start.seconds - dayStart) / windowSeconds) * 100);
	const areaWidthPercentage = $derived((maxDaySeconds / windowSeconds) * 100);

	/** Depth of a row in the deck: 0 = front, 1 and 2 = visible cards behind, deeper = invisible. */
	function layerOf(rowIndex: number): number {
		return Math.min((rowIndex - current + total) % total, VISIBLE_BACK_CARDS + 1);
	}

	function next() {
		current = (current + 1) % total;
	}

	function previous() {
		current = (current - 1 + total) % total;
	}

	let deckRef = $state<HTMLDivElement>(null!);
	let nextButtonRef = $state<HTMLButtonElement>(null!);

	let swipeStart: { id: number; x: number; y: number } | null = null;
	let suppressClick = false;

	function handlePointerDown(e: PointerEvent) {
		swipeStart = { id: e.pointerId, x: e.clientX, y: e.clientY };
		suppressClick = false;
	}

	function handlePointerUp(e: PointerEvent) {
		if (!swipeStart || swipeStart.id !== e.pointerId) return;
		const dx = e.clientX - swipeStart.x;
		const dy = e.clientY - swipeStart.y;
		swipeStart = null;
		if (Math.abs(dy) < SWIPE_MIN_PX || Math.abs(dy) <= Math.abs(dx)) return;

		suppressClick = true;
		if (dy < 0) next();
		else previous();
	}

	function handlePointerCancel() {
		swipeStart = null;
	}

	// The click that follows a swipe must not open a lesson detail.
	function handleClickCapture(e: MouseEvent) {
		if (!suppressClick) return;
		suppressClick = false;
		e.preventDefault();
		e.stopPropagation();
	}

	// Same directions as the swipe: up = next, down = previous.
	async function handleKeydown(e: KeyboardEvent) {
		// A swipe whose click never came must not swallow a keyboard Enter on a lesson.
		suppressClick = false;
		if (e.key === 'ArrowUp') next();
		else if (e.key === 'ArrowDown') previous();
		else return;
		e.preventDefault();

		// A focused front lesson becomes inert after cycling; keep focus in the deck.
		await tick();
		if (!deckRef.contains(document.activeElement)) nextButtonRef.focus();
	}
</script>

<!-- Swipe and arrow keys are shortcuts; the pill buttons are the accessible way to cycle. Arrow keys
     work while focus is inside the deck (a pill button or a front lesson). -->
<!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
<div
	bind:this={deckRef}
	role="group"
	aria-label="Paralelní hodiny {start.time}–{end.time}, karta {current + 1} z {total}"
	class="absolute inset-y-0 isolate z-20 touch-pan-x select-none"
	style:left="{leftPercentage}%"
	style:width="{widthPercentage}%"
	onpointerdown={handlePointerDown}
	onpointerup={handlePointerUp}
	onpointercancel={handlePointerCancel}
	onclickcapture={handleClickCapture}
	onkeydown={handleKeydown}
>
	{#each parallelGroups as lessonGroup, rowIndex (rowIndex)}
		{@const layer = layerOf(rowIndex)}
		<div
			class={cn(
				'pointer-events-none absolute inset-0 transition-[transform,opacity]',
				layer > VISIBLE_BACK_CARDS && 'opacity-0',
				// The lessons layer spans the whole grid; translated, it would widen the scroll area.
				layer !== 0 && 'overflow-x-clip'
			)}
			style:transition-duration="{CYCLE_DURATION}ms"
			style:transform="translate({layer * PILE_OFFSET}px, {-layer * PILE_OFFSET}px)"
			style:z-index={VISIBLE_BACK_CARDS + 1 - layer}
			inert={layer !== 0}
		>
			<!-- Plain card, shown while the row is behind the front. Narrower by the whole pile
			     offset, so even the deepest visible card ends at the window's right edge. -->
			<div
				class={cn(
					'absolute left-0 rounded-lg border-2 transition-opacity',
					layer === 1
						? 'border-foreground/70 bg-muted/60'
						: 'border-foreground/40 bg-background/60',
					layer === 0 && 'opacity-0'
				)}
				style:transition-duration="{CYCLE_DURATION}ms"
				style:right="{VISIBLE_BACK_CARDS * PILE_OFFSET}px"
				style:top="{VERTICAL_MARGIN}px"
				style:bottom="{VERTICAL_MARGIN}px"
			></div>
			<!-- The row's lessons; they fade in once the card has moved to the front. -->
			<div
				class={cn('absolute inset-y-0 opacity-0 transition-opacity', layer === 0 && 'opacity-100')}
				style:transition-duration="{CYCLE_DURATION}ms"
				style:transition-delay={layer === 0 ? `${CYCLE_DURATION}ms` : '0ms'}
				style:left="{areaLeftPercentage}%"
				style:width="{areaWidthPercentage}%"
			>
				{#each lessonGroup as lesson, index (`${lesson.start.time}-${index}`)}
					<LessonTile
						class="pointer-events-auto"
						{timetable}
						{lesson}
						{day}
						{timetableType}
						parallelGroups={1}
						parallelGroupIndex={0}
						fullHeight
						adjacentLeft={index > 0}
						adjacentRight={index < lessonGroup.length - 1}
					/>
				{/each}
			</div>
		</div>
	{/each}

	<!-- Pager pill right of the deck, so it doesn't cover the front lessons. Fixed size; the arrows
	     match the swipe: up = next, down = previous. -->
	<div
		class="absolute top-1/2 z-10 flex h-16 w-7 -translate-y-1/2 flex-col items-center justify-between rounded-full border border-foreground/60 bg-card/90 text-xs font-semibold tabular-nums shadow-sm"
		style:left="calc(100% + {PILL_GAP}px)"
	>
		<button
			type="button"
			bind:this={nextButtonRef}
			aria-label="Další"
			class="flex size-6 cursor-pointer items-center justify-center rounded-full hover:bg-muted focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
			onclick={next}
		>
			<ChevronUpIcon class="size-4" />
		</button>
		<span aria-hidden="true">{current + 1}/{total}</span>
		<button
			type="button"
			aria-label="Předchozí"
			class="flex size-6 cursor-pointer items-center justify-center rounded-full hover:bg-muted focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
			onclick={previous}
		>
			<ChevronDownIcon class="size-4" />
		</button>
	</div>
</div>
