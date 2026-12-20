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
	let failedAt = $state('');

	onMount(async () => {
		const connected = await canConnectToServer();
		if (!connected) {
			failedAt = new Date().toLocaleString('cs-CZ', {
				day: 'numeric',
				month: 'numeric',
				year: 'numeric',
				hour: 'numeric',
				minute: '2-digit',
				second: '2-digit',
				timeZoneName: 'short'
			});
		}
		canConnect = connected;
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
			<Empty.Header class="max-w-md lg:max-w-4xl">
				<Empty.Media variant="icon" class="size-12 rounded-xl text-destructive lg:size-14">
					<ServerOffIcon class="size-6 lg:size-7" />
				</Empty.Media>
				<Empty.Title class="font-sans text-lg break-words text-destructive lg:text-4xl">
					Nepodařilo se spojit se serverem
					<span class="whitespace-nowrap">˘︿˘</span>
				</Empty.Title>
				<Empty.Description class="text-base break-words lg:text-xl">
					Zkuste to prosím za chvíli znovu.
				</Empty.Description>
				<Empty.Description class="text-sm lg:text-base">
					<a href={PUBLIC_API_URL} rel="external" target="_blank" class="break-all">
						{PUBLIC_API_URL}
					</a>
					· <span class="whitespace-nowrap">{failedAt}</span>
				</Empty.Description>
			</Empty.Header>
			<Empty.Content>
				<Button variant="outline" size="lg" onclick={() => location.reload()}>Zkusit znovu</Button>
			</Empty.Content>
		</Empty.Root>
	</div>
{/if}
