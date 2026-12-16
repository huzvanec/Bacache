<script lang="ts" module>
	import { cn } from '$lib/utils';

	export interface LessonStackProps {
		/** One time window of `Day.lessons`: parallel rows of lessons in sequence. Each row is one card. */
		parallelGroups: Lesson[][];
		day: Day;
		timetable: Timetable;
		timetableType: TimetableType;
	}

	/** Cycling direction: 1 = next (card thrown up), -1 = previous (card thrown down). */
	type Direction = 1 | -1;

	type Gesture =
		// The front card follows the pointer; `offset` is the vertical drag distance (negative = up).
		| { phase: 'drag'; offset: number }
		// The front card flies off and the peeking card takes its place.
		| { phase: 'throw'; direction: Direction };

	interface CardVisual {
		x: number;
		y: number;
		// Of the whole card (deep cards are invisible).
		opacity: number;
		// Of the plain card shown behind the front.
		backOpacity: number;
		// Of the row's lessons.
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
	// Gap between the deck and the pager pill on its right.
	const PILL_GAP = 2; // px

	const restingPosition = (layer: number) => ({ x: layer * PILE_OFFSET, y: -layer * PILE_OFFSET });
</script>

<script lang="ts">
	import { ChevronDownIcon, ChevronUpIcon } from '@lucide/svelte';
	import { tick } from 'svelte';
	import { MediaQuery } from 'svelte/reactivity';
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

	const reducedMotion = new MediaQuery('prefers-reduced-motion: reduce');

	let deckRef = $state<HTMLDivElement>(null!);
	let nextButtonRef = $state<HTMLButtonElement>(null!);
	let deckHeight = $state(0);

	let gesture = $state<Gesture | null>(null);

	const direction = $derived.by<Direction | null>(() => {
		if (!gesture) return null;
		if (gesture.phase === 'throw') return gesture.direction;
		if (gesture.offset === 0) return null;
		return gesture.offset < 0 ? 1 : -1;
	});
	// 0 = front card at rest, 1 = front card gone and the peeking card in front.
	const progress = $derived.by<number>(() => {
		if (!gesture) return 0;
		if (gesture.phase === 'throw') return 1;
		return Math.min(1, Math.abs(gesture.offset) / Math.max(1, deckHeight));
	});
	// The row coming to the front: the next one when dragging up, the previous one when dragging down.
	const peekRow = $derived(direction === null ? null : (current + direction + total) % total);

	function rubberBand(offset: number): number {
		const limit = deckHeight * RUBBER_BAND_FROM;
		const distance = Math.abs(offset);
		if (distance <= limit) return offset;
		return Math.sign(offset) * (limit + (distance - limit) * RUBBER_BAND_FACTOR);
	}

	/** Depth of a row in the deck: 0 = front, 1 and 2 = visible cards behind, deeper = invisible. */
	function layerOf(rowIndex: number): number {
		return Math.min((rowIndex - current + total) % total, VISIBLE_BACK_CARDS + 1);
	}

	function cardVisual(rowIndex: number): CardVisual {
		const dragging = gesture?.phase === 'drag';

		if (gesture && rowIndex === current) {
			let y = 0;
			if (!reducedMotion.current) {
				y =
					gesture.phase === 'throw' ? -gesture.direction * deckHeight : rubberBand(gesture.offset);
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

		if (rowIndex === peekRow) {
			// Rises from the first card behind the front to the front. A row from deeper in the pile
			// (the previous one when dragging down) fades in instead of popping up over that card.
			const from = restingPosition(1);
			const fromDeep = layerOf(rowIndex) > VISIBLE_BACK_CARDS;
			return {
				x: from.x * (1 - progress),
				y: from.y * (1 - progress),
				opacity: fromDeep ? Math.min(1, progress / THROW_PROGRESS) : 1,
				backOpacity: 1 - progress,
				lessonsOpacity: progress,
				zIndex: PEEK_Z,
				animated: !dragging,
				snapPosition: false
			};
		}

		const layer = layerOf(rowIndex);
		return {
			...restingPosition(layer),
			opacity: layer <= VISIBLE_BACK_CARDS ? 1 : 0,
			backOpacity: layer === 0 ? 0 : 1,
			lessonsOpacity: layer === 0 ? 1 : 0,
			zIndex: VISIBLE_BACK_CARDS + 1 - layer,
			animated: true,
			// Flying back from off the row to the pile would cross the day a second time.
			snapPosition: rowIndex === justThrown
		};
	}

	// The row thrown last; it rejoins the pile without flying back across the day.
	let justThrown = $state<number | null>(null);
	let throwTimer: ReturnType<typeof setTimeout> | undefined;

	function throwCard(throwDirection: Direction) {
		if (gesture?.phase === 'throw') return;
		// The flying card becomes inert; keep focus in the deck.
		const hadFocus = deckRef.contains(document.activeElement);
		const thrownGroups = parallelGroups;
		gesture = { phase: 'throw', direction: throwDirection };
		throwTimer = setTimeout(async () => {
			gesture = null;
			// The timetable changed mid-throw: `current` was already reset for the new rows.
			if (thrownGroups !== parallelGroups) return;
			justThrown = current;
			current = (current + throwDirection + total) % total;
			await tick();
			if (hadFocus && deckRef && !deckRef.contains(document.activeElement)) nextButtonRef.focus();
		}, CYCLE_DURATION);
	}

	$effect(() => () => clearTimeout(throwTimer));

	const next = () => throwCard(1);
	const previous = () => throwCard(-1);

	let pointerStart: { id: number; x: number; y: number } | null = null;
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
			gesture.offset = dy;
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
			gesture = { phase: 'drag', offset: dy };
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

		if (offset !== 0 && (progress >= THROW_PROGRESS || flicked)) throwCard(offset < 0 ? 1 : -1);
		// Springs back.
		else gesture = null;
	}

	function handlePointerCancel(e: PointerEvent) {
		if (!pointerStart || pointerStart.id !== e.pointerId) return;
		pointerStart = null;
		if (gesture?.phase === 'drag') gesture = null;
	}

	// The capture can end without a pointerup (e.g. the window lost focus): spring back.
	function handleLostPointerCapture() {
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

	// Same directions as the swipe: up = next, down = previous.
	function handleKeydown(e: KeyboardEvent) {
		// A drag whose click never came must not swallow a keyboard Enter on a lesson.
		suppressClick = false;
		if (e.key === 'ArrowUp') next();
		else if (e.key === 'ArrowDown') previous();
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
	{#each parallelGroups as lessonGroup, rowIndex (rowIndex)}
		{@const visual = cardVisual(rowIndex)}
		{@const duration = visual.animated ? `${CYCLE_DURATION}ms` : '0ms'}
		{@const cardDuration = visual.snapPosition ? `0ms, ${CYCLE_DURATION}ms` : duration}
		<div
			class={cn(
				'pointer-events-none absolute inset-0 transition-[transform,opacity] ease-[cubic-bezier(0.2,0.8,0.2,1)]',
				// The lessons layer spans the whole grid; translated, it would widen the scroll area.
				rowIndex !== current && 'overflow-x-clip'
			)}
			style:transition-duration={cardDuration}
			style:transform="translate({visual.x}px, {visual.y}px)"
			style:opacity={visual.opacity}
			style:z-index={visual.zIndex}
			inert={rowIndex !== current || gesture?.phase === 'throw'}
		>
			<!-- Plain card, shown while the row is behind the front. Narrower by the whole pile
			     offset, so even the deepest visible card ends at the window's right edge. -->
			<div
				class={cn(
					'absolute left-0 rounded-lg border-2 transition-opacity',
					layerOf(rowIndex) === 1 || rowIndex === peekRow
						? 'border-foreground/70 bg-muted/60'
						: 'border-foreground/40 bg-background/60'
				)}
				style:transition-duration={duration}
				style:opacity={visual.backOpacity}
				style:right="{VISIBLE_BACK_CARDS * PILE_OFFSET}px"
				style:top="{VERTICAL_MARGIN}px"
				style:bottom="{VERTICAL_MARGIN}px"
			></div>
			<!-- The row's lessons. -->
			<div
				class="absolute inset-y-0 transition-opacity"
				style:transition-duration={duration}
				style:opacity={visual.lessonsOpacity}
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
