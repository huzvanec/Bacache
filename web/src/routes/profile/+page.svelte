<script lang="ts">
	import { resolve } from '$app/paths';
	import { api, isAuthenticated, logOut } from '$lib/api.svelte';
	import Header from '$lib/components/header/header.svelte';
	import RequireConnection from '$lib/components/require-connection/require-connection.svelte';
	import * as Avatar from '$lib/components/ui/avatar';
	import Button from '$lib/components/ui/button/button.svelte';
	import Separator from '$lib/components/ui/separator/separator.svelte';
	import { cn } from '$lib/utils';
	import type { User } from '$types/user';
	import { CopyIcon } from '@lucide/svelte';
	import type { HTMLAttributes } from 'svelte/elements';
	import { RETURN_QUERY_KEY } from '../login/+page.svelte';
	import { asSafeReturnUrl } from '$lib/return';
	import { goto } from '$app/navigation';
	import Skeleton from '$lib/components/ui/skeleton/skeleton.svelte';

	async function fetchUser(): Promise<User | null> {
		if (!(await isAuthenticated())) {
			const login = new URL(resolve('/login'), window.location.origin);
			login.searchParams.set(RETURN_QUERY_KEY, asSafeReturnUrl(window.location.href));

			// eslint-disable-next-line svelte/no-navigation-without-resolve
			goto(login);
			return null;
		}

		return await api.get('/user').json<User>();
	}
</script>

{#snippet copyableParagraph(value: string, props?: HTMLAttributes<HTMLParagraphElement>)}
	{@const { class: className, ...restProps } = props ?? {}}
	<p class={cn('flex items-center gap-1', className)} {...restProps}>
		{value}
		<Button size="icon-sm" variant="ghost" onclick={() => navigator.clipboard.writeText(value)}>
			<CopyIcon />
		</Button>
	</p>
{/snippet}

<RequireConnection>
	<div class="absolute top-0 left-0 flex h-svh w-full flex-col">
		<Header />
		<div class="flex w-full flex-1 justify-center">
			<div class="flex h-full w-full max-w-200 flex-col items-center gap-10 p-10">
				{#await fetchUser()}
					<div class="flex gap-4">
						<Skeleton class="size-25 rounded-full lg:size-40" />
						<div class="flex h-full flex-col items-start justify-center gap-2">
							<Skeleton class="h-[1.4rem] w-40" />
							<Skeleton class="h-[1.2rem] w-10" />
						</div>
					</div>
					<div class="flex size-full flex-col gap-4">
						{#each { length: 5 }}
							<Skeleton class="h-[1.3rem] w-full" />
						{/each}
					</div>
				{:then user}
					{#if user}
						<div class="flex gap-4">
							<Avatar.Root class="size-25 lg:size-40">
								<Avatar.Image
									src={user.profile_picture_url}
									alt={user.name}
									referrerpolicy="no-referrer"
								/>
								<Avatar.Fallback>{user.abbreviation}</Avatar.Fallback>
							</Avatar.Root>
							<div class="flex h-full flex-col items-start justify-center">
								<h1 class="text-xl font-bold">{user.name}</h1>
								<p class="text-sm text-gray-300">@{user.abbreviation}</p>
							</div>
						</div>
						<div class="flex w-full flex-col gap-4">
							<h1 class="text-2xl">Účet</h1>
							<div class="grid grid-cols-2 items-center gap-2 text-xs sm:text-sm">
								<Separator class="col-span-3" />
								<p>Jméno</p>
								{@render copyableParagraph(user.name!)}
								<Separator class="col-span-3" />
								<p>Zkratka</p>
								{@render copyableParagraph('@' + user.abbreviation!)}
								<Separator class="col-span-3" />
								<p>Email</p>
								{@render copyableParagraph(user.email!)}
								<Separator class="col-span-3" />
								<p class="text-gray-500">UUID</p>
								{@render copyableParagraph(user.uuid, { class: 'text-gray-500' })}
								<Separator class="col-span-3" />
							</div>
						</div>
						<Button onclick={logOut} variant="outline" class="self-end">Odhlásit se</Button>
					{/if}
				{/await}
			</div>
		</div>
	</div>
</RequireConnection>
