<script lang="ts" module>
	import { portal } from '$lib/portal';
	import type { HTMLAttributes } from 'svelte/elements';

	export type RequireConnectionProps = HTMLAttributes<HTMLDivElement>;
</script>

<script lang="ts">
	import { canConnectToServer } from '$lib/api.svelte';
	import { cn } from '$lib/utils';
	import { onMount } from 'svelte';
	import { PUBLIC_API_URL } from '$env/static/public';

	let canConnect = $state<boolean | null>(null);

	onMount(async () => {
		canConnect = await canConnectToServer();
	});

	const { children, class: className, ...restProps }: RequireConnectionProps = $props();
</script>

{#if canConnect === null || canConnect}
	{@render children?.()}
{:else}
	<div
		use:portal
		class={cn(
			'fixed top-1/2 left-1/2 z-50 flex h-min min-h-1/2 w-[90%] -translate-1/2 flex-col items-center justify-center gap-2 rounded-lg border-2 border-red-500 bg-secondary/50 text-red-500 shadow-sm',
			className
		)}
		{...restProps}
	>
		<p class="text-lg font-bold lg:text-2xl">Nepodařilo se spojit se serverem</p>
		<p class="text-sm lg:text-lg">
			Běží
			<a href={PUBLIC_API_URL} rel="external" target="_blank" class="underline">
				{PUBLIC_API_URL}
			</a>?
		</p>
	</div>
{/if}
