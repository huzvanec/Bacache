<script lang="ts" module>
	import { portal } from '$lib/portal';
	import type { HTMLAttributes } from 'svelte/elements';

	export type RequireConnectionProps = HTMLAttributes<HTMLDivElement>;
</script>

<script lang="ts">
	import { canConnectToServer } from '$lib/api.svelte';
	import Button from '$lib/components/ui/button/button.svelte';
	import * as Empty from '$lib/components/ui/empty';
	import { cn } from '$lib/utils';
	import { ServerOffIcon } from '@lucide/svelte';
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
	<!-- covers the whole page, so the half-loaded page underneath doesn't show through -->
	<div
		use:portal
		class={cn('fixed inset-0 z-100 flex overflow-auto bg-background', className)}
		{...restProps}
	>
		<Empty.Root>
			<Empty.Header>
				<Empty.Media variant="icon" class="text-destructive"><ServerOffIcon /></Empty.Media>
				<Empty.Title class="break-words text-destructive">
					Nepodařilo se spojit se serverem
				</Empty.Title>
				<Empty.Description class="break-words">Zkuste to prosím za chvíli znovu.</Empty.Description>
				<Empty.Description class="text-xs break-all">
					<a href={PUBLIC_API_URL} rel="external" target="_blank">{PUBLIC_API_URL}</a>
				</Empty.Description>
			</Empty.Header>
			<Empty.Content>
				<Button variant="outline" onclick={() => location.reload()}>Zkusit znovu</Button>
			</Empty.Content>
		</Empty.Root>
	</div>
{/if}
