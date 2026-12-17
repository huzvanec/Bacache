<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { canConnectToServer, deleteSessionCookies, isAuthenticated } from '$lib/api.svelte';
	import SuccessSpinner from '$lib/components/success-spinner/success-spinner.svelte';
	import { redirectToReturnUrlSafely } from '$lib/return';
	import { onMount } from 'svelte';

	let success = $state<boolean | null>(null);
	const postSuccessLoadTime = 1500;

	onMount(async () => {
		if (!(await canConnectToServer())) {
			success = false;
		} else if (!(await isAuthenticated())) {
			success = false;
			await deleteSessionCookies();
		} else {
			success = true;
		}
		setTimeout(() => {
			if (success) {
				redirectToReturnUrlSafely();
			} else {
				goto(resolve('/login'));
			}
		}, postSuccessLoadTime);
	});
</script>

<div class="absolute top-0 left-0 flex h-svh w-full flex-col items-center justify-center gap-5">
	<SuccessSpinner {success} size={200} />
</div>
