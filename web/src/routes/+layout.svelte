<script lang="ts" module>
	const VERSION = '1.1';
</script>

<script lang="ts">
	import favicon from '$lib/assets/favicon.svg';
	import { Toaster } from '$lib/components/ui/sonner';
	import { onMount } from 'svelte';
	import '../app.css';
	import { logOut } from '$lib/api.svelte';

	let { children } = $props();

	onMount(() => {
		const storedVersion = localStorage.getItem('v');
		if (storedVersion != VERSION) logOut();
		localStorage.setItem('v', VERSION);
	});
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
</svelte:head>

<Toaster />

{@render children?.()}
