<script lang="ts" module>
	import { cn } from '$lib/utils';

	export interface LessonStackProps {
		/** One time window of `Day.lessons`: parallel rows of lessons in sequence. */
		parallelGroups: Lesson[][];
		/** Abbreviation of the class in a class timetable, `null` otherwise (see `buildDeckCards`). */
		classAbbreviation: string | null;
		/** Most parallel rows that fit the day row. */
		maxRows: number;
		day: Day;
		timetable: Timetable;
		timetableType: TimetableType;
	}

	/** Where the thrown front card flies off. */
	type Motion = 'up' | 'down';

	type Gesture =
		// The front card follows the pointer; `offset` is the vertical drag distance (negative = up).
		| { phase: 'drag'; offset: number }
		// Next card: the front card flies off and the peeking card takes its place.
		| { phase: 'throw'; motion: Motion }
		// Previous card: it flies in transparent from below up to the front while the front card sinks
		// to the first place behind it. `moving` is false for the one frame that places it below.
		| { phase: 'pullBack'; moving: boolean };

	interface CardVisual {
		x: number;
		y: number;
		// Of the whole card (deep cards are invisible).
		opacity: number;
		// Of the plain card shown behind the front.
		backOpacity: number;
		// Of the card's lessons.
		lessonsOpacity: number;
		zIndex: number;
		// Off while the card follows the pointer.
		animated: boolean;
		// Move without a transition, but still fade (the thrown card rejoining the pile).
		snapPosition: boolean;
	}

	// Same vertical margin as a lesson (see lesson.svelte).
	const VERTICAL_MARGIN = 2; // px
	// Offset of each card behind the front one, up and to the right.
	const PILE_OFFSET = 4; // px
	// Cards behind the front one that are drawn; deeper ones are invisible.
	const VISIBLE_BACK_CARDS = 2;
	const FRONT_Z = VISIBLE_BACK_CARDS + 3;
	const PEEK_Z = VISIBLE_BACK_CARDS + 2;
	const CYCLE_DURATION = 250; // ms
	// Vertical movement (larger than the horizontal one) after which the deck takes the pointer.
	const DRAG_START_PX = 8;
	// Released past this share of the deck height, the card is thrown; otherwise it springs back.
	const THROW_PROGRESS = 0.35;
	// A flick this fast (in the drag direction) throws the card even when it was moved less.
	const FLICK_VELOCITY = 0.4; // px/ms
	const FLICK_MIN_PX = 12;
	// Only pointer moves this recent count for the release velocity.
	const VELOCITY_WINDOW = 100; // ms
	// Beyond this share of the deck height the card follows the pointer with resistance.
	const RUBBER_BAND_FROM = 0.5;
	const RUBBER_BAND_FACTOR = 0.4;
	// The dragged card fades down to this opacity at full progress.
	const DRAG_MIN_OPACITY = 0.3;
	// Gap between the deck and the pager pill on its right, and the pill's width.
	const PILL_GAP = 2; // px
	const PILL_WIDTH = 28; // px
	/** Room the pager pill takes right of a deck; the timetable keeps it free after the grid. */
	export const DECK_PILL_ROOM_PX = PILL_GAP + PILL_WIDTH;

	const restingPosition = (layer: number) => ({ x: layer * PILE_OFFSET, y: -layer * PILE_OFFSET });
</script>

<script lang="ts">
	import { ChevronDownIcon, ChevronUpIcon } from '@lucide/svelte';
	import { tick } from 'svelte';
	import { MediaQuery } from 'svelte/reactivity';
	import LessonTile from '../lesson/lesson.svelte';
	import { buildDeckCards, isAnchorRow, subWindows, touchesNext, touchesPrevious } from '$lib/deck';
	import type { Day, Lesson, Timetable } from '$types/timetable';
	import type { TimetableType } from '../../../routes/timetable/+page.svelte';

	const {
		parallelGroups,
		classAbbreviation,
		maxRows,
		day,
		timetable,
		timetableType
	}: LessonStackProps = $props();

	const cards = $derived(buildDeckCards(parallelGroups, { classAbbreviation, maxRows }));
	const total = $derived(cards.length);
	// The first card holds the class's normal day and is laid out like a normal day.
	const hasBaseCard = $derived(isAnchorRow(cards[0]![0]!, classAbbreviation));

	// Index of the front card; overridden by cycling, back to the first card when the timetable
	// changes or the cards are regrouped (a resize can change how many rows fit).
	let current = $derived.by<number>(() => {
		void parallelGroups;
		void total;
		return 0;
	});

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

	const reducedMotion = new MediaQuery('prefers-reduced-motion: reduce');

	let deckRef = $state<HTMLDivElement>(null!);
	let nextButtonRef = $state<HTMLButtonElement>(null!);
	let deckHeight = $state(0);

	let gesture = $state<Gesture | null>(null);

	// A swipe in either direction steps to the next card; the up arrow to the previous one.
	const step = $derived.by<1 | -1 | null>(() => {
		if (!gesture) return null;
		if (gesture.phase === 'throw') return 1;
		if (gesture.phase === 'pullBack') return -1;
		return gesture.offset === 0 ? null : 1;
	});
	// 0 = front card at rest, 1 = front card gone and the peeking card in front.
	const progress = $derived.by<number>(() => {
		if (!gesture) return 0;
		if (gesture.phase !== 'drag') return 1;
		return Math.min(1, Math.abs(gesture.offset) / Math.max(1, deckHeight));
	});
	// The card coming to the front.
	const peekCard = $derived(step === null ? null : (current + step + total) % total);

	function rubberBand(offset: number): number {
		const limit = deckHeight * RUBBER_BAND_FROM;
		const distance = Math.abs(offset);
		if (distance <= limit) return offset;
		return Math.sign(offset) * (limit + (distance - limit) * RUBBER_BAND_FACTOR);
	}

	/** Depth of a card in the deck: 0 = front, 1 and 2 = visible cards behind, deeper = invisible. */
	function layerOf(cardIndex: number): number {
		return Math.min((cardIndex - current + total) % total, VISIBLE_BACK_CARDS + 1);
	}

	function cardVisual(cardIndex: number): CardVisual {
		const dragging = gesture?.phase === 'drag';

		if (gesture?.phase === 'pullBack') {
			if (cardIndex === peekCard) {
				// Starts transparent below the pile, shifted like its back cards, so it rises from the
				// back of the pile the way the up arrow points.
				const fromBack = restingPosition(VISIBLE_BACK_CARDS);
				return {
					x: gesture.moving ? 0 : fromBack.x,
					y: gesture.moving || reducedMotion.current ? 0 : deckHeight,
					opacity: gesture.moving ? 1 : 0,
					backOpacity: 0,
					lessonsOpacity: 1,
					zIndex: FRONT_Z,
					animated: gesture.moving,
					snapPosition: false
				};
			}
			if (cardIndex === current && gesture.moving) {
				return {
					...restingPosition(1),
					opacity: 1,
					backOpacity: 1,
					lessonsOpacity: 0,
					zIndex: PEEK_Z,
					animated: true,
					snapPosition: false
				};
			}
		} else if (gesture && cardIndex === current) {
			let y = 0;
			if (!reducedMotion.current) {
				y =
					gesture.phase === 'throw'
						? (gesture.motion === 'up' ? -1 : 1) * deckHeight
						: rubberBand(gesture.offset);
			}
			return {
				x: 0,
				y,
				opacity: 1,
				backOpacity: 0,
				lessonsOpacity: gesture.phase === 'throw' ? 0 : 1 - progress * (1 - DRAG_MIN_OPACITY),
				zIndex: FRONT_Z,
				animated: !dragging,
				snapPosition: false
			};
		}

		if (cardIndex === peekCard) {
			// The next card rises from the first card behind the front to the front.
			const from = restingPosition(1);
			return {
				x: from.x * (1 - progress),
				y: from.y * (1 - progress),
				opacity: 1,
				backOpacity: 1 - progress,
				lessonsOpacity: progress,
				zIndex: PEEK_Z,
				animated: !dragging,
				snapPosition: false
			};
		}

		const layer = layerOf(cardIndex);
		return {
			...restingPosition(layer),
			opacity: layer <= VISIBLE_BACK_CARDS ? 1 : 0,
			backOpacity: layer === 0 ? 0 : 1,
			lessonsOpacity: layer === 0 ? 1 : 0,
			zIndex: VISIBLE_BACK_CARDS + 1 - layer,
			animated: true,
			// Flying back from off the day row to the pile would cross the day a second time.
			snapPosition: cardIndex === justThrown
		};
	}

	// The card thrown last; it rejoins the pile without flying back across the day.
	let justThrown = $state<number | null>(null);
	let throwTimer: ReturnType<typeof setTimeout> | undefined;

	let pullBackFrame: number | undefined;

	/** Ends a throw or pull-back after its animation: moves `current` by `cycleStep`. */
	function finishCycle(cycleStep: 1 | -1) {
		// The front card becomes inert while it moves; keep focus in the deck.
		const hadFocus = deckRef.contains(document.activeElement);
		const cycledGroups = parallelGroups;
		const cycledTotal = total;
		throwTimer = setTimeout(async () => {
			gesture = null;
			// The timetable changed meanwhile: `current` was already reset for the new cards.
			if (cycledGroups !== parallelGroups || cycledTotal !== total) return;
			justThrown = cycleStep === 1 ? current : null;
			current = (current + cycleStep + total) % total;
			await tick();
			if (hadFocus && deckRef && !deckRef.contains(document.activeElement)) nextButtonRef.focus();
		}, CYCLE_DURATION);
	}

	function throwCard(motion: Motion) {
		if (gesture && gesture.phase !== 'drag') return;
		finishCycle(1);
		gesture = { phase: 'throw', motion };
	}

	function pullBack() {
		if (gesture) return;
		gesture = { phase: 'pullBack', moving: false };
		// Let the browser paint the card below the deck first, so it flies in from there.
		pullBackFrame = requestAnimationFrame(() => {
			pullBackFrame = requestAnimationFrame(() => {
				gesture = { phase: 'pullBack', moving: true };
				finishCycle(-1);
			});
		});
	}

	$effect(() => () => {
		clearTimeout(throwTimer);
		if (pullBackFrame !== undefined) cancelAnimationFrame(pullBackFrame);
	});

	// Down: the front card is thrown down and the next card comes forward.
	const next = () => throwCard('down');
	// Up: the previous card rises from below, back to the front.
	const previous = () => pullBack();

	let pointerStart: { id: number; x: number; y: number } | null = null;
	// Where the drag started (past `DRAG_START_PX`): the card follows the pointer from there without a jump.
	let dragOriginY = 0;
	let moves: { y: number; time: number }[] = [];
	let suppressClick = false;

	function handlePointerDown(e: PointerEvent) {
		// A stale suppression must not swallow this press's click.
		suppressClick = false;
		if (gesture || e.button !== 0) return;
		// A new press replaces one whose release happened outside the deck.
		pointerStart = { id: e.pointerId, x: e.clientX, y: e.clientY };
		moves = [{ y: e.clientY, time: e.timeStamp }];
	}

	function handlePointerMove(e: PointerEvent) {
		if (!pointerStart || pointerStart.id !== e.pointerId) return;
		if (e.pointerType === 'mouse' && e.buttons === 0) {
			// The mouse was released outside the deck before a drag started.
			pointerStart = null;
			return;
		}
		const dx = e.clientX - pointerStart.x;
		const dy = e.clientY - pointerStart.y;
		moves = [
			...moves.filter((move) => e.timeStamp - move.time <= VELOCITY_WINDOW),
			{ y: e.clientY, time: e.timeStamp }
		];

		if (gesture?.phase === 'drag') {
			gesture.offset = e.clientY - dragOriginY;
			return;
		}
		if (gesture) return;
		if (Math.abs(dx) >= DRAG_START_PX && Math.abs(dx) > Math.abs(dy)) {
			// A horizontal pan: the browser scrolls the grid.
			pointerStart = null;
			return;
		}
		if (Math.abs(dy) >= DRAG_START_PX && Math.abs(dy) > Math.abs(dx)) {
			// Keep the pointer even when it leaves the deck; the click after the drag is swallowed.
			deckRef.setPointerCapture(e.pointerId);
			suppressClick = true;
			dragOriginY = e.clientY;
			gesture = { phase: 'drag', offset: 0 };
		}
	}

	function handlePointerUp(e: PointerEvent) {
		if (!pointerStart || pointerStart.id !== e.pointerId) return;
		pointerStart = null;
		if (gesture?.phase !== 'drag') return;

		const offset = gesture.offset;
		// Only the movement just before the release counts: a pause then a release is no flick.
		const recent = [
			...moves.filter((move) => e.timeStamp - move.time <= VELOCITY_WINDOW),
			{ y: e.clientY, time: e.timeStamp }
		];
		const first = recent[0]!;
		const last = recent.at(-1)!;
		const velocity = last.time > first.time ? (last.y - first.y) / (last.time - first.time) : 0;
		const flicked =
			Math.abs(offset) >= FLICK_MIN_PX &&
			Math.abs(velocity) >= FLICK_VELOCITY &&
			Math.sign(velocity) === Math.sign(offset);

		if (offset !== 0 && (progress >= THROW_PROGRESS || flicked))
			throwCard(offset < 0 ? 'up' : 'down');
		// Springs back.
		else gesture = null;
	}

	function handlePointerCancel(e: PointerEvent) {
		if (!pointerStart || pointerStart.id !== e.pointerId) return;
		pointerStart = null;
		if (gesture?.phase === 'drag') gesture = null;
	}

	// The capture can end without a pointerup (e.g. the window lost focus): spring back. Only the
	// deck's own capture counts: on touch the element under the finger (e.g. a lesson's text) holds
	// an implicit capture, loses it when the deck takes the pointer, and the event bubbles here.
	function handleLostPointerCapture(e: PointerEvent) {
		if (e.target !== deckRef) return;
		if (!pointerStart || pointerStart.id !== e.pointerId) return;
		pointerStart = null;
		if (gesture?.phase === 'drag') gesture = null;
	}

	// The click that follows a drag must not open a lesson detail.
	function handleClickCapture(e: MouseEvent) {
		if (!suppressClick) return;
		suppressClick = false;
		e.preventDefault();
		e.stopPropagation();
	}

	// Like the pill arrows: up = previous, down = next.
	function handleKeydown(e: KeyboardEvent) {
		// A drag whose click never came must not swallow a keyboard Enter on a lesson.
		suppressClick = false;
		if (e.key === 'ArrowUp') previous();
		else if (e.key === 'ArrowDown') next();
		else return;
		e.preventDefault();
	}
</script>

<!-- Swipe and arrow keys are shortcuts; the pill buttons are the accessible way to cycle. Arrow keys
     work while focus is inside the deck (a pill button or a front lesson). -->
<!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
<div
	bind:this={deckRef}
	bind:clientHeight={deckHeight}
	role="group"
	aria-label="Paralelní hodiny {start.time}–{end.time}, karta {current + 1} z {total}"
	data-moving={gesture ? '' : undefined}
	class="absolute inset-y-0 isolate z-20 touch-pan-x select-none"
	style:left="{leftPercentage}%"
	style:width="{widthPercentage}%"
	onpointerdown={handlePointerDown}
	onpointermove={handlePointerMove}
	onpointerup={handlePointerUp}
	onpointercancel={handlePointerCancel}
	onlostpointercapture={handleLostPointerCapture}
	onclickcapture={handleClickCapture}
	onkeydown={handleKeydown}
>
	{#each cards as card, cardIndex (cardIndex)}
		{@const visual = cardVisual(cardIndex)}
		{@const duration = visual.animated ? `${CYCLE_DURATION}ms` : '0ms'}
		{@const cardDuration = visual.snapPosition ? `0ms, ${CYCLE_DURATION}ms` : duration}
		<div
			class={cn(
				'pointer-events-none absolute inset-0 transition-[transform,opacity] ease-[cubic-bezier(0.2,0.8,0.2,1)]',
				// The lessons layer spans the whole grid; translated, it would widen the scroll area.
				cardIndex !== current && 'overflow-x-clip'
			)}
			style:transition-duration={cardDuration}
			style:transform="translate({visual.x}px, {visual.y}px)"
			style:opacity={visual.opacity}
			style:z-index={visual.zIndex}
			inert={cardIndex !== current || (!!gesture && gesture.phase !== 'drag')}
		>
			<!-- Plain card, shown while the card is behind the front. Narrower by the whole pile
			     offset, so even the deepest visible card ends at the window's right edge. -->
			<div
				class={cn(
					'absolute left-0 rounded-lg border-2 transition-opacity',
					layerOf(cardIndex) === 1 || cardIndex === peekCard
						? 'border-foreground/70 bg-muted/60'
						: 'border-foreground/40 bg-background/60'
				)}
				style:transition-duration={duration}
				style:opacity={visual.backOpacity}
				style:right="{VISIBLE_BACK_CARDS * PILE_OFFSET}px"
				style:top="{VERTICAL_MARGIN}px"
				style:bottom="{VERTICAL_MARGIN}px"
			></div>
			<!-- The card's lessons. -->
			<div
				class="absolute inset-y-0 transition-opacity"
				style:transition-duration={duration}
				style:opacity={visual.lessonsOpacity}
				style:left="{areaLeftPercentage}%"
				style:width="{areaWidthPercentage}%"
			>
				{#if cardIndex === 0 && hasBaseCard}
					<!-- The base card: each sub-window laid out like a window of a normal day. -->
					{#each subWindows(card) as subWindow, subWindowIndex (subWindowIndex)}
						{#each subWindow as lessonGroup, parallelGroupIndex (parallelGroupIndex)}
							{#each lessonGroup as lesson, index (`${lesson.start.time}-${index}`)}
								<LessonTile
									class="pointer-events-auto"
									{timetable}
									{lesson}
									{day}
									{timetableType}
									parallelGroups={subWindow.length}
									{parallelGroupIndex}
									adjacentLeft={touchesPrevious(lessonGroup, index)}
									adjacentRight={touchesNext(lessonGroup, index)}
								/>
							{/each}
						{/each}
					{/each}
				{:else}
					<!-- A single-row card: the row's lessons at full height. -->
					{#each card as lessonGroup, rowIndex (rowIndex)}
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
								adjacentLeft={touchesPrevious(lessonGroup, index)}
								adjacentRight={touchesNext(lessonGroup, index)}
							/>
						{/each}
					{/each}
				{/if}
			</div>
		</div>
	{/each}

	<!-- Pager pill right of the deck, so it doesn't cover the front lessons. Fixed size; the arrows
	     step through the cards: up = previous, down = next. -->
	<div
		class="absolute top-1/2 z-10 flex h-16 -translate-y-1/2 flex-col items-center justify-between rounded-full border border-foreground/60 bg-card/90 text-xs font-semibold tabular-nums shadow-sm"
		style:width="{PILL_WIDTH}px"
		style:left="calc(100% + {PILL_GAP}px)"
	>
		<button
			type="button"
			aria-label="Předchozí"
			class="flex size-6 cursor-pointer items-center justify-center rounded-full hover:bg-muted focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
			onclick={previous}
		>
			<ChevronUpIcon class="size-4" />
		</button>
		<span aria-hidden="true">{current + 1}/{total}</span>
		<button
			type="button"
			bind:this={nextButtonRef}
			aria-label="Další"
			class="flex size-6 cursor-pointer items-center justify-center rounded-full hover:bg-muted focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
			onclick={next}
		>
			<ChevronDownIcon class="size-4" />
		</button>
	</div>
</div>
