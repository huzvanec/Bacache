<script lang="ts" module>
	export const RETURN_QUERY_KEY = 'r';
</script>

<script lang="ts">
	import { goto, replaceState } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { PUBLIC_API_URL } from '$env/static/public';
	import { isAuthenticated } from '$lib/api.svelte';
	import Footer from '$lib/components/footer/footer.svelte';
	import GoogleButton from '$lib/components/google-button/google-button.svelte';
	import Header from '$lib/components/header/header.svelte';
	import RequireConnection from '$lib/components/require-connection/require-connection.svelte';
	import RequireTurnstile from '$lib/components/require-turnstile/require-turnstile.svelte';
	import * as Card from '$lib/components/ui/card';
	import * as Tabs from '$lib/components/ui/tabs';
	import { deleteReturnUrl, redirectToUrlSafely, storeReturnUrlSafely } from '$lib/return';
	import { onMount } from 'svelte';

	let mounted = $state<boolean>(false);

	onMount(async () => {
		const url = new URL(window.location.href);
		const returnUrl = url.searchParams.get(RETURN_QUERY_KEY);

		if (await isAuthenticated()) {
			if (returnUrl) {
				redirectToUrlSafely(returnUrl);
			} else {
				goto(resolve('/profile'));
			}
		}

		if (returnUrl) {
			storeReturnUrlSafely(returnUrl);
		} else deleteReturnUrl();

		url.searchParams.delete(RETURN_QUERY_KEY);
		// eslint-disable-next-line svelte/no-navigation-without-resolve
		replaceState(url, history.state);

		mounted = true;
	});

	function googleLogin() {
		window.location.href = `${PUBLIC_API_URL}/auth/google`;
	}
</script>

{#if mounted}
	<RequireTurnstile>
		<RequireConnection>
			<div class="absolute flex h-svh w-full flex-col">
				<Header />
				<main class="flex min-h-[80svh] w-full flex-1 justify-center">
					<Tabs.Root value="google" class="mt-[10%] max-w-[90%] min-w-1/3">
						<Tabs.List>
							<Tabs.Trigger value="google">Google účtem</Tabs.Trigger>
							<Tabs.Trigger value="bakalari" disabled>Bakaláři účtem</Tabs.Trigger>
						</Tabs.List>
						<Tabs.Content value="google">
							<Card.Root>
								<Card.Header>
									<Card.Title>Přihlášení Google účtem</Card.Title>
									<Card.Description>Přihlašte se školním Google účtem</Card.Description>
								</Card.Header>
								<Card.Content>
									<GoogleButton onclick={googleLogin} />
								</Card.Content>
							</Card.Root>
						</Tabs.Content>
					</Tabs.Root>
				</main>
				<Footer />
			</div>
		</RequireConnection>
	</RequireTurnstile>
{/if}
