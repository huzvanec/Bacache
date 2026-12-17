<script lang="ts" module>
	export interface TurnstileProps extends WithChildren {
		token?: string;
		onverified?: () => void;
	}
</script>

<script lang="ts">
	import type { WithChildren } from 'bits-ui';
	import { Turnstile } from 'svelte-turnstile';
	import rainbowPlsDance from '../../assets/rainbow-pls-dance.gif';
	import rainbowPlsSpin from '../../assets/rainbow-pls-spin.gif';
	import { PUBLIC_COOKIE_DOMAIN, PUBLIC_TURNSTILE_KEY } from '$env/static/public';
	import { setCookie } from '$lib/cookies';

	let { children, token = $bindable<string>(), onverified = () => {} }: TurnstileProps = $props();

	let turnstile = $state<boolean>(false);

	const loaded = performance.now();

	let viewContent = $state<boolean>(false);

	$effect(() => {
		if (viewContent) {
			onverified();
		}
	});
</script>

{#if viewContent}
	{@render children?.()}
{:else}
	<div class="absolute top-0 left-0 flex size-full flex-col items-center justify-center gap-10">
		<h1 class="font-heading text-[min(max(1.9rem,4svw),4rem)] font-bold">
			Ahojky, jen si tě ověříme...
		</h1>
		<img class="rainbow" src={turnstile ? rainbowPlsSpin : rainbowPlsDance} alt="rainbow-pls" />
		<div class="h-17.75">
			<Turnstile
				siteKey={PUBLIC_TURNSTILE_KEY}
				size="normal"
				on:callback={(event) => {
					const danceDuration = 11 * 0.1 * 1000; // ms
					const waitUntilSpin = danceDuration - ((performance.now() - loaded) % danceDuration);
					setTimeout(() => {
						turnstile = true;
						const spinDuration = 7 * 0.1 * 1000 + 200; // ms
						setTimeout(() => {
							token = event.detail.token;
							setCookie('cf_turnstile', token, {
								expires: new Date(Date.now() + 5 * 60 * 1000),
								domain: PUBLIC_COOKIE_DOMAIN
							});
							viewContent = true;
						}, spinDuration);
					}, waitUntilSpin);
				}}
			/>
		</div>
	</div>
{/if}

<style>
	@keyframes rainbow {
		from {
			filter: hue-rotate(0deg);
		}
		to {
			filter: hue-rotate(360deg);
		}
	}

	.rainbow {
		animation: rainbow linear infinite calc(10 * 0.1s);
	}
</style>
