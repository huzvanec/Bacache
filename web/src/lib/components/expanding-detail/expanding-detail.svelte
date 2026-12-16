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
		/** Size of the expanded card. Needs `!` to override the tile size set inline. */
		expandedClass?: ClassValue;
		/** Classes of the content wrapper inside the expanded card. */
		contentClass?: ClassValue;
		/** Rendered while the detail is closed; hidden while it is open. */
		tile: Snippet<[ExpandingDetailTileProps]>;
		detail: Snippet;
	}

	const DETAIL_DURATION = 300; // ms
</script>

<script lang="ts">
	import { XIcon } from '@lucide/svelte';
	import Button from '../ui/button/button.svelte';

	const {
		cardClass,
		expandedClass = 'h-80! min-h-80! w-1/2! max-w-150! min-w-80!',
		contentClass,
		tile,
		detail
	}: ExpandingDetailProps = $props();

	let tileElement: HTMLElement | null = null;
	let preOpen = $state<{ x: number; y: number; w: number; h: number } | null>(null);
	let openStart = $state<boolean>(false);
	let openFinish = $state<boolean>(false);

	const ref: Attachment<HTMLElement> = (node) => {
		tileElement = node;
		return () => {
			if (tileElement === node) tileElement = null;
		};
	};

	async function open() {
		if (preOpen || openStart || openFinish || !tileElement) return;

		const rect = tileElement.getBoundingClientRect();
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

	async function close() {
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
		close();
	}
</script>

<svelte:window onkeydown={handleKeydown} />

<div
	use:portal
	onclick={close}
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
			'fixed z-50 border-2 border-foreground transition-all ease-[cubic-bezier(0.2,0.8,0.2,1)]',
			openStart && 'top-1/2! left-1/2! -translate-1/2 rounded-lg',
			openStart && expandedClass,
			cardClass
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
				openFinish && 'opacity-100',
				contentClass
			)}
		>
			<Button class="absolute top-1 right-1" size="icon-lg" variant="ghost" onclick={close}>
				<XIcon />
			</Button>
			{@render detail()}
		</div>
	</div>
{:else if !openStart && !openFinish}
	{@render tile({ open, ref })}
{/if}
