<script lang="ts" module>
	export interface LogoProps {
		sizeRem: number;
		singleLetterUpToLg?: boolean;
	}
</script>

<script lang="ts">
	import { cn } from '$lib/utils';

	let { sizeRem, singleLetterUpToLg = false }: LogoProps = $props();

	const descSizeRem = $derived(sizeRem / 6.4);
</script>

<div class="flex flex-col">
	<p
		class={cn(
			'text-right font-heading font-black text-foreground text-shadow-accent text-shadow-lg',
			singleLetterUpToLg && 'overflow-hidden max-lg:max-w-[1ch]'
		)}
		style="font-size: {sizeRem}rem; line-height: calc({sizeRem}rem * 1.0);"
	>
		Bacache
	</p>
	<p
		class={cn('text-right text-foreground/50', singleLetterUpToLg && 'max-lg:text-[0px]!')}
		style="font-size: {descSizeRem}rem; line-height: calc({descSizeRem}rem * 1.0);"
	>
		/baˈkaʃ/
	</p>
</div>
