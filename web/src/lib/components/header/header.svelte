<script lang="ts">
	import { resolve } from '$app/paths';
	import { logOut } from '$lib/api.svelte';
	import Logo from '$lib/components/logo/logo.svelte';
	import Button from '$lib/components/ui/button/button.svelte';
	import * as DropdownMenu from '$lib/components/ui/dropdown-menu/';
	import { getCookie } from '$lib/cookies';
	import { LogInIcon, UserRoundIcon } from '@lucide/svelte';

	// Read when the header mounts; every page mounts its own header.
	const authenticated = getCookie('authenticated') === 'true';
</script>

<header class="flex w-full flex-row items-center rounded-b-lg bg-secondary/50 p-2 lg:p-5">
	<a href={resolve('/')}>
		<Logo sizeRem={3} singleLetterUpToLg={true} />
	</a>
	<div class="flex h-full flex-1 items-center justify-end gap-2">
		<Button class="underline" variant="ghost" href={resolve('/timetable')}>Rozvrh</Button>
		{#if authenticated}
			<DropdownMenu.Root>
				<DropdownMenu.Trigger>
					{#snippet child({ props })}
						<Button {...props} variant="outline" size="icon-lg">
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
	</div>
</header>
