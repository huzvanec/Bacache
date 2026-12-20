<script lang="ts">
	import { resolve } from '$app/paths';
	import { logOut } from '$lib/api.svelte';
	import { changelogSeen } from '$lib/changelog-seen.svelte';
	import Button from '$lib/components/ui/button/button.svelte';
	import * as DropdownMenu from '$lib/components/ui/dropdown-menu/';
	import { getCookie } from '$lib/cookies';
	import { LogInIcon, UserRoundIcon } from '@lucide/svelte';

	// Read when the menu mounts; every page mounts its own header / top bar.
	const authenticated = getCookie('authenticated') === 'true';
</script>

{#if authenticated}
	<DropdownMenu.Root>
		<DropdownMenu.Trigger>
			{#snippet child({ props })}
				<Button
					{...props}
					variant="outline"
					size="icon-lg"
					class="relative"
					aria-label={changelogSeen.unseen ? 'Můj profil, nová verze Bacache' : 'Můj profil'}
				>
					<UserRoundIcon />
					{#if changelogSeen.unseen}
						<span
							class="absolute -top-1 -right-1 size-2.5 rounded-full bg-green-500 ring-2 ring-background"
						></span>
					{/if}
				</Button>
			{/snippet}
		</DropdownMenu.Trigger>
		<DropdownMenu.Content>
			<DropdownMenu.Label>Můj profil</DropdownMenu.Label>
			<DropdownMenu.Group>
				<DropdownMenu.Item>
					{#snippet child({ props })}
						<a {...props} href={resolve('/profile')}>Profil</a>
					{/snippet}
				</DropdownMenu.Item>
			</DropdownMenu.Group>
			<DropdownMenu.Separator />
			<DropdownMenu.Group>
				<DropdownMenu.Label>Bacache</DropdownMenu.Label>
				<DropdownMenu.Item>
					{#snippet child({ props })}
						<a {...props} href={resolve('/changelog')}>
							Changelog
							{#if changelogSeen.unseen}
								<span class="size-2 rounded-full bg-green-500"></span>
								<span class="sr-only">(nové)</span>
							{/if}
						</a>
					{/snippet}
				</DropdownMenu.Item>
			</DropdownMenu.Group>
			<DropdownMenu.Separator />
			<DropdownMenu.Item onclick={logOut}>Odhlásit se</DropdownMenu.Item>
		</DropdownMenu.Content>
	</DropdownMenu.Root>
{:else}
	<Button variant="outline" size="lg" href="/login">
		Přihlásit se
		<LogInIcon />
	</Button>
{/if}
