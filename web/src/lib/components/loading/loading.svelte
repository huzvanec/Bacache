<script lang="ts" module>
	import { cn } from '$lib/utils';
	import type { HTMLAttributes } from 'svelte/elements';

	export type LoadingProps = HTMLAttributes<HTMLDivElement> & {
		sizePx?: number;
	};
</script>

<script lang="ts">
	const { class: className, sizePx = 80, ...restProps }: LoadingProps = $props();
	const fontSizePx = $derived(sizePx / 3);
</script>

<div
	class={cn('relative grid place-items-center', className)}
	style:width="{sizePx}px"
	style:height="{sizePx}px"
	{...restProps}
>
	<div
		class="col-start-1 row-start-1 size-full rounded-[20px] p-2.5 blur-md
		       [mask:conic-gradient(#000_0_0)_content-box_exclude,conic-gradient(#000_0_0)]
		       before:absolute before:inset-0 before:animate-[spin-pulse] before:bg-[repeating-conic-gradient(#0000_0_5%,var(--accent),#0000_20%_50%)]
		       before:content-['']
		       before:animation-duration-[1.5s] before:repeat-infinite"
	></div>

	<span
		style:font-size="{fontSizePx}px"
		style:line-height="{fontSizePx}px"
		class="col-start-1 row-start-1 font-heading font-black text-accent"
	>
		B
	</span>
</div>

<style>
	@keyframes -global-spin-pulse {
		0% {
			rotate: 0turn;
			animation-timing-function: cubic-bezier(0.5, 0.2, 0.5, 0.8);
		}
		50% {
			rotate: 0.5turn;
			animation-timing-function: cubic-bezier(0.5, 0.2, 0.5, 0.8);
		}
		100% {
			rotate: 1turn;
		}
	}
</style>
