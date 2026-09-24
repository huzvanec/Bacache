<script lang="ts">
	import { page } from '$app/state';
	import { PUBLIC_API_URL } from '$env/static/public';
	import RequireTurnstile from '$lib/components/require-turnstile/require-turnstile.svelte';

	function afterTurnstile() {
		window.location.replace(`${PUBLIC_API_URL}/invite/${page.params.token}`);
	}
</script>

<RequireTurnstile onverified={afterTurnstile} />
