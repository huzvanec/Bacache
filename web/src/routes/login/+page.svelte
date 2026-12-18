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
			<div class="absolute flex min-h-svh w-full flex-col">
				<Header />
				<main class="flex w-full flex-1 items-center justify-center px-4 py-8">
					<Tabs.Root value="google" class="w-full max-w-sm">
						<Tabs.List class="w-full">
							<Tabs.Trigger value="google">Google účtem</Tabs.Trigger>
							<Tabs.Trigger value="bakalari" disabled>Bakaláři účtem</Tabs.Trigger>
						</Tabs.List>
						<Tabs.Content value="google">
							<Card.Root>
								<Card.Header>
									<Card.Title>Přihlášení Google účtem</Card.Title>
									<Card.Description>Přihlašte se školním Google účtem</Card.Description>
								</Card.Header>
								<Card.Content class="flex flex-col gap-3">
									<!-- the button fills the card's width -->
									<div class="flex *:w-full! *:max-w-none!">
										<GoogleButton onclick={googleLogin} />
									</div>
									<p class="text-sm text-muted-foreground">
										Přihlásit se může jen pozvaný uživatel. Použijte Google účet s e-mailem, na
										který vám přišla pozvánka.
									</p>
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
