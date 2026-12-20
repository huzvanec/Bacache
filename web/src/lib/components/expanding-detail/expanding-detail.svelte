<script lang="ts" module>
	import { portal } from '$lib/portal';
	import { cn } from '$lib/utils';
	import { tick, type Snippet } from 'svelte';
	import type { Attachment } from 'svelte/attachments';
	import type { ClassValue } from 'svelte/elements';

	export interface ExpandingDetailTileProps {
		/** Opens the detail, morphing it from the tile's rect. */
		open: () => void;
		/** Attach to the tile element: its rect is where the detail morphs from and back to. */
		ref: Attachment<HTMLElement>;
	}

	export interface ExpandingDetailProps {
		/**
		 * Classes of the open card (e.g. background). While morphing, its corners and border blend
		 * from the tile's own to the open card's.
		 */
		cardClass?: ClassValue;
		/** Size of the expanded card; the card is centered in the viewport. */
		expandedClass?: ClassValue;
		/** Classes of the content wrapper inside the expanded card. */
		contentClass?: ClassValue;
		/** Rendered while the detail is closed; hidden while it is open. */
		tile: Snippet<[ExpandingDetailTileProps]>;
		detail: Snippet;
	}

	type Phase = 'closed' | 'opening' | 'open' | 'closing';

	/** Corner radii in px: top-left, top-right, bottom-right, bottom-left. */
	type Radii = [number, number, number, number];

	/** Border widths in px: top, right, bottom, left. */
	type Borders = [number, number, number, number];

	/** Visual state of the card: its rect on screen, its corner radii and border widths as they look. */
	interface CardState {
		rect: DOMRect;
		radii: Radii;
		borders: Borders;
	}

	const DETAIL_DURATION = 300; // ms
	// The content fades in after the card opens and out before it starts to close.
	const CONTENT_FADE_DURATION = 100; // ms
	const EASING = 'cubic-bezier(0.2,0.8,0.2,1)';
	// Keyframes of the morph; between them the corner radii are interpolated linearly.
	const MORPH_STEPS = 16;

	const RADIUS_PROPERTIES = [
		'borderTopLeftRadius',
		'borderTopRightRadius',
		'borderBottomRightRadius',
		'borderBottomLeftRadius'
	] as const;

	const BORDER_PROPERTIES = [
		'borderTopWidth',
		'borderRightWidth',
		'borderBottomWidth',
		'borderLeftWidth'
	] as const;

	function stateOf(element: HTMLElement): CardState {
		const style = getComputedStyle(element);
		return {
			rect: element.getBoundingClientRect(),
			radii: RADIUS_PROPERTIES.map((property) => parseFloat(style[property]) || 0) as Radii,
			borders: BORDER_PROPERTIES.map((property) => parseFloat(style[property]) || 0) as Borders
		};
	}

	const lerp = (from: number, to: number, t: number) => from + (to - from) * t;

	/**
	 * Keyframes that morph the card (laid out at `open.rect`, `transform-origin: top left`) from `from`
	 * to `to` by `transform`. The radii and border widths are divided by the current scale, so the
	 * corners and the border look like the tile's on the tile and like the open card's when open,
	 * instead of being squashed by the scale.
	 */
	function morphKeyframes(open: DOMRect, from: CardState, to: CardState): Keyframe[] {
		const keyframes: Keyframe[] = [];
		for (let step = 0; step <= MORPH_STEPS; step++) {
			const t = step / MORPH_STEPS;
			const x = lerp(from.rect.x, to.rect.x, t);
			const y = lerp(from.rect.y, to.rect.y, t);
			const sx = Math.max(0.001, lerp(from.rect.width, to.rect.width, t) / Math.max(1, open.width));
			const sy = Math.max(
				0.001,
				lerp(from.rect.height, to.rect.height, t) / Math.max(1, open.height)
			);
			const keyframe: Keyframe = {
				offset: t,
				opacity: 1,
				transform: `translate(${x - open.x}px, ${y - open.y}px) scale(${sx}, ${sy})`
			};
			RADIUS_PROPERTIES.forEach((property, corner) => {
				const radius = lerp(from.radii[corner], to.radii[corner], t);
				keyframe[property] = `${radius / sx}px ${radius / sy}px`;
			});
			BORDER_PROPERTIES.forEach((property, side) => {
				const width = lerp(from.borders[side], to.borders[side], t);
				// Top and bottom are scaled vertically, right and left horizontally.
				keyframe[property] = `${width / (side % 2 === 0 ? sy : sx)}px`;
			});
			keyframes.push(keyframe);
		}
		return keyframes;
	}
</script>

<script lang="ts">
	import { XIcon } from '@lucide/svelte';
	import { MediaQuery } from 'svelte/reactivity';
	import Button from '../ui/button/button.svelte';

	const {
		cardClass,
		expandedClass = 'h-80 min-h-80 w-1/2 max-w-150 min-w-80',
		contentClass,
		tile,
		detail
	}: ExpandingDetailProps = $props();

	const reducedMotion = new MediaQuery('prefers-reduced-motion: reduce');

	let tileElement: HTMLElement | null = null;
	let cardElement = $state<HTMLDivElement | null>(null);
	let backdropElement = $state<HTMLDivElement | null>(null);

	let phase: Phase = 'closed';
	// The card and the backdrop are in the DOM; the tile is hidden (it stays mounted to be measured).
	let mounted = $state<boolean>(false);
	let contentVisible = $state<boolean>(false);
	let timer: ReturnType<typeof setTimeout> | undefined;
	let animations: Animation[] = [];

	const ref: Attachment<HTMLElement> = (node) => {
		tileElement = node;
		return () => {
			if (tileElement === node) tileElement = null;
		};
	};

	$effect(() => () => clearTimeout(timer));

	/**
	 * Animates the card and the backdrop between the tile and the open state. The animations keep
	 * their end state (`fill`); the previous ones are cancelled once the new ones apply. Without a tile
	 * or with reduced motion the card only fades.
	 */
	function animate(opening: boolean) {
		if (!cardElement || !backdropElement) return;
		const options: KeyframeAnimationOptions = {
			duration: DETAIL_DURATION,
			easing: EASING,
			fill: 'both'
		};
		const fade = opening ? [{ opacity: 0 }, { opacity: 1 }] : [{ opacity: 1 }, { opacity: 0 }];
		const previous = animations;

		// The card is laid out in its open geometry and ends untransformed when open, so its rect
		// (also while the opening animation holds its end state) is the open one.
		const openState = stateOf(cardElement);
		// Measured at each start: the tile may have moved (scrolled) since the detail opened.
		const tileState: CardState | null =
			tileElement && !reducedMotion.current ? stateOf(tileElement) : null;

		const cardKeyframes = tileState
			? morphKeyframes(
					openState.rect,
					opening ? tileState : openState,
					opening ? openState : tileState
				)
			: fade;
		animations = [
			cardElement.animate(cardKeyframes, options),
			backdropElement.animate(fade, options)
		];
		for (const animation of previous) animation.cancel();
	}

	async function open() {
		if (phase !== 'closed' || !tileElement) return;
		phase = 'opening';

		mounted = true;
		await tick();
		if (!cardElement || !backdropElement) {
			phase = 'closed';
			mounted = false;
			return;
		}
		animate(true);
		timer = setTimeout(() => {
			phase = 'open';
			contentVisible = true;
		}, DETAIL_DURATION);
	}

	function close() {
		if (phase !== 'open') return;
		phase = 'closing';

		contentVisible = false;
		timer = setTimeout(() => {
			animate(false);
			timer = setTimeout(() => {
				mounted = false;
				animations = [];
				phase = 'closed';
			}, DETAIL_DURATION);
		}, CONTENT_FADE_DURATION);
	}

	function handleKeydown(e: KeyboardEvent) {
		// already handled by a popover opened inside the detail: close only the popover
		if (e.key !== 'Escape' || e.defaultPrevented) return;
		close();
	}
</script>

<svelte:window onkeydown={handleKeydown} />

{#if mounted}
	<!-- Transparent until `open` starts the animations, before the first paint. -->
	<div
		bind:this={backdropElement}
		use:portal
		onclick={close}
		role="presentation"
		class="fixed top-0 left-0 z-40 size-full bg-secondary/10 opacity-0 backdrop-blur-lg"
	></div>

	<div
		bind:this={cardElement}
		use:portal
		class={cn(
			'fixed inset-0 z-50 m-auto origin-top-left rounded-lg border-2 border-foreground opacity-0 contain-layout',
			expandedClass,
			cardClass
		)}
	>
		<div
			class={cn(
				'relative flex size-full flex-col items-center justify-center gap-4 px-8 opacity-0 transition-opacity',
				contentVisible && 'opacity-100',
				contentClass
			)}
			style:transition-duration="{CONTENT_FADE_DURATION}ms"
		>
			<Button class="absolute top-1 right-1" size="icon-lg" variant="ghost" onclick={close}>
				<XIcon />
			</Button>
			{@render detail()}
		</div>
	</div>
{/if}

<!-- `display: contents` keeps the tile's layout; `visibility` hides it while the detail is open. -->
<div class={cn('contents', mounted && 'invisible')}>
	{@render tile({ open, ref })}
</div>
