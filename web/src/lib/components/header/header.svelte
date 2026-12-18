<script lang="ts">
	import { resolve } from '$app/paths';
	import Logo from '$lib/components/logo/logo.svelte';
	import Button from '$lib/components/ui/button/button.svelte';
	import UserMenu from '$lib/components/user-menu/user-menu.svelte';
</script>

<header class="flex w-full flex-row items-center rounded-b-lg bg-secondary/50 p-2 lg:p-5">
	<a href={resolve('/')}>
		<Logo sizeRem={3} singleLetterUpToLg={true} />
	</a>
	<div class="flex h-full flex-1 items-center justify-end gap-2">
		<Button class="underline" variant="ghost" href={resolve('/timetable')}>Rozvrh</Button>
		<UserMenu />
	</div>
</header>
