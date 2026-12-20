<script lang="ts">
	import dayjs from '$lib/dayjs';
	import { cn } from '$lib/utils';
	import changelog from 'virtual:changelog';
	import VersionBadge from './version-badge.svelte';

	interface VersionListProps {
		/** the version currently in view */
		active: string | null;
		onSelect: (version: string) => void;
	}

	let { active, onSelect }: VersionListProps = $props();
</script>

<ul class="flex flex-col gap-1">
	{#each changelog as version (version.version)}
		<li>
			<button
				type="button"
				class={cn(
					'flex w-full cursor-pointer flex-wrap items-center gap-x-2 rounded-lg px-3 py-2 text-left outline-none hover:bg-muted/50 focus-visible:ring-3 focus-visible:ring-ring/50',
					version.version === active && 'bg-muted'
				)}
				aria-current={version.version === active ? 'true' : undefined}
				onclick={() => onSelect(version.version)}
			>
				<span class="font-medium">{version.version}</span>
				<VersionBadge {version} />
				{#if version.date}
					<span class="w-full text-xs text-muted-foreground">
						{dayjs(version.date).format('D. M. YYYY')}
					</span>
				{/if}
			</button>
		</li>
	{/each}
</ul>
