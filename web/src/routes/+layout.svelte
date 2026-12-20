<script lang="ts">
	import { dev } from '$app/environment';
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { updated } from '$app/state';
	import favicon from '$lib/assets/favicon.svg';
	import { initChangelogSeen, latestVersion } from '$lib/changelog-seen.svelte';
	import { Toaster } from '$lib/components/ui/sonner';
	import { onMount, untrack } from 'svelte';
	import { toast } from 'svelte-sonner';
	import '../app.css';

	let { children } = $props();

	onMount(() => {
		if (!initChangelogSeen()) return;

		toast(`Bacache ${latestVersion} je tady.`, {
			description: 'Podívejte se, co je nového.',
			action: { label: 'Changelog', onClick: () => goto(resolve('/changelog')) },
			duration: 5000,
			position: 'bottom-center'
		});
	});

	// a new build was deployed while the app is open
	$effect(() => {
		if (dev || !updated.current) return;

		// untracked: the toast state must not rerun the effect and bring a dismissed toast back
		untrack(() =>
			toast('Je dostupná nová verze Bacache.', {
				action: { label: 'Obnovit', onClick: () => window.location.reload() },
				duration: Infinity,
				closeButton: true,
				position: 'bottom-center'
			})
		);
	});
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
</svelte:head>

<Toaster />

{@render children?.()}
