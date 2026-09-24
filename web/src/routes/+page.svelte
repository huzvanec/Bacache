<script lang="ts">
	import Footer from '$lib/components/footer/footer.svelte';
	import Header from '$lib/components/header/header.svelte';
	import Logo from '$lib/components/logo/logo.svelte';
	import Button from '$lib/components/ui/button/button.svelte';
	import { ArrowRightIcon } from '@lucide/svelte';
</script>

<div class="absolute flex h-svh w-full flex-col">
	<Header />
	<main
		class="flex min-h-[80%] w-full flex-1 flex-col items-center justify-center gap-[5%] lg:flex-row"
	>
		<Logo sizeRem={Math.min(window.innerWidth / 80, 8)} />
		<div>
			<Button href="/timetable" size="lg" class="h-10 text-lg shadow-sm shadow-accent">
				Rozvrh
				<ArrowRightIcon />
			</Button>
		</div>
	</main>
	<Footer />
</div>
