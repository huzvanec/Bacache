<script lang="ts">
	import { resolve } from '$app/paths';
	import { logOut } from '$lib/api.svelte';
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
				<Button {...props} variant="outline" size="icon-lg" aria-label="Můj profil">
					<UserRoundIcon />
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
			<DropdownMenu.Item onclick={logOut}>Odhlásit se</DropdownMenu.Item>
		</DropdownMenu.Content>
	</DropdownMenu.Root>
{:else}
	<Button variant="outline" size="lg" href="/login">
		Přihlásit se
		<LogInIcon />
	</Button>
{/if}
