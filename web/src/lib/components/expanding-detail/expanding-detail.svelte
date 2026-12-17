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
		/** Classes of the morphing card in both states (background, rounded and border sides). */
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

	const DETAIL_DURATION = 300; // ms
	// The content fades out before the card starts to close (see `duration-100` below).
	const CONTENT_FADE_DURATION = 100; // ms
	const EASING = 'cubic-bezier(0.2,0.8,0.2,1)';

	/** Transform that makes a box at `to` (with `transform-origin: top left`) cover `from`. */
	function coverTransform(from: DOMRect, to: DOMRect): string {
		const sx = from.width / Math.max(1, to.width);
		const sy = from.height / Math.max(1, to.height);
		return `translate(${from.x - to.x}px, ${from.y - to.y}px) scale(${sx}, ${sy})`;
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

	const ref: Attachment<HTMLElement> = (node) => {
		tileElement = node;
		return () => {
			if (tileElement === node) tileElement = null;
		};
	};

	$effect(() => () => clearTimeout(timer));

	/**
	 * Sets the card's and the backdrop's state: `collapsed` = on the tile's rect (`tileRect`), or
	 * transparent without a tile or with reduced motion. Only `transform` and `opacity` change.
	 */
	function setVisual(collapsed: boolean, tileRect: DOMRect | null, animate: boolean) {
		if (!cardElement || !backdropElement) return;
		const duration = animate ? `${DETAIL_DURATION}ms` : '0ms';
		cardElement.style.transitionDuration = duration;
		backdropElement.style.transitionDuration = duration;
		backdropElement.style.opacity = collapsed ? '0' : '1';

		if (!collapsed) {
			cardElement.style.transform = 'none';
			cardElement.style.opacity = '1';
		} else if (tileRect && !reducedMotion.current) {
			// The card is laid out in its open geometry; without a transform its rect is the open one.
			cardElement.style.transform = 'none';
			cardElement.style.transform = coverTransform(tileRect, cardElement.getBoundingClientRect());
			cardElement.style.opacity = '1';
		} else {
			cardElement.style.transform = 'none';
			cardElement.style.opacity = '0';
		}
	}

	async function open() {
		if (phase !== 'closed' || !tileElement) return;
		phase = 'opening';

		const tileRect = tileElement.getBoundingClientRect();
		mounted = true;
		await tick();
		if (!cardElement || !backdropElement) {
			phase = 'closed';
			mounted = false;
			return;
		}
		// Start on the tile, without a transition.
		setVisual(true, tileRect, false);
		// Commit the start state (style flush), otherwise e.g. Firefox has nothing to transition from.
		void cardElement.getBoundingClientRect();
		setVisual(false, null, true);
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
			// Measured again: the tile may have moved (scrolled) since the detail opened.
			const tileRect = tileElement?.getBoundingClientRect() ?? null;
			setVisual(true, tileRect, true);
			timer = setTimeout(() => {
				mounted = false;
				phase = 'closed';
			}, DETAIL_DURATION);
		}, CONTENT_FADE_DURATION);
	}

	function handleKeydown(e: KeyboardEvent) {
		if (e.key !== 'Escape') return;
		close();
	}
</script>

<svelte:window onkeydown={handleKeydown} />

{#if mounted}
	<!-- Start states are set by `open` before the first paint; opacity 0 until then. -->
	<div
		bind:this={backdropElement}
		use:portal
		onclick={close}
		role="presentation"
		class="fixed top-0 left-0 z-40 size-full bg-secondary/10 backdrop-blur-lg transition-opacity"
		style="opacity: 0; transition-duration: 0ms; transition-timing-function: {EASING};"
	></div>

	<div
		bind:this={cardElement}
		use:portal
		class={cn(
			'fixed inset-0 z-50 m-auto origin-top-left rounded-lg border-2 border-foreground transition-[transform,opacity]',
			expandedClass,
			cardClass
		)}
		style="opacity: 0; transition-duration: 0ms; transition-timing-function: {EASING};"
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
