<script lang="ts">
	import { latestVersion } from '$lib/changelog-seen.svelte';
	import type { Version } from 'virtual:changelog';
	import StatusBadge from './status-badge.svelte';

	let { version }: { version: Version } = $props();
</script>

{#if version.unreleased}
	<StatusBadge text="UNRELEASED" color="muted" />
{:else if version.version === latestVersion}
	<StatusBadge text="LATEST" color="green" />
{/if}
