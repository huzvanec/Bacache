<script>
	import { resolve } from '$app/paths';
</script>

<footer
	class="flex w-full flex-col items-center justify-between gap-10 rounded-t-lg bg-accent/20 p-5 text-sm md:flex-row"
>
	<div class="flex flex-row items-center gap-5">
		<a
			href={resolve('/')}
			class="font-heading text-3xl font-black text-shadow-accent text-shadow-lg"
		>
			B
		</a>
		<p class="font-bold text-nowrap">© {new Date().getFullYear()} Bacache</p>
	</div>
	<p>
		Tento projekt je nezávislou iniciativou. Není oficiální službou systému
		<span class="italic">Bakaláři</span>, ani není nijak spojen se společností
		<span class="italic">BAKALÁŘI software s.r.o.</span>, není jí sponzorován, podporován ani
		schválen. Všechny registrované ochranné známky a názvy produktů jsou vlastnictvím společnosti
		<span class="italic">BAKALÁŘI software s.r.o.</span> či jejich příslušných vlastníků.
	</p>
</footer>
