<script>
	import Footer from '$lib/components/footer/footer.svelte';
	import Header from '$lib/components/header/header.svelte';
</script>

<Header />
<div class="my-5 flex flex-col gap-2 px-5">
	<h1 class="mb-1 text-2xl font-bold">Zásady ochrany osobních údajů</h1>
	<p class="mb-8 text-sm">Bacache · cachu.jeme.cz · platné od 20. 9. 2026</p>

	<h2 class="mt-8 mb-2 text-lg font-semibold">Správce údajů</h2>
	<p class="mb-3 leading-relaxed">
		Lukáš Javorek, e-mail <strong class="font-semibold">cachu[zavináč]jeme.cz</strong>. Na tuto
		adresu pište cokoli, co se týká vašich osobních údajů.
	</p>

	<h2 class="mt-8 mb-2 text-lg font-semibold">Co zpracováváme a proč</h2>
	<p class="mb-3 leading-relaxed">
		Při přihlášení přes Google od něj převezmeme vaši e-mailovou adresu, jméno, profilový obrázek a
		identifikátor účtu. Potřebujeme je k vedení vašeho účtu a k fungování aplikace, právním základem
		je plnění smlouvy (čl. 6 odst. 1 písm. b GDPR). Bez nich účet zřídit nelze.
	</p>
	<p class="mb-3 leading-relaxed">
		Server navíc automaticky zaznamenává IP adresu a technické údaje o přístupu, a to z oprávněného
		zájmu na bezpečném provozu (písm. f). Automatizované rozhodování ani profilování neprovádíme.
	</p>

	<h2 class="mt-8 mb-2 text-lg font-semibold">Komu se údaje dostanou</h2>
	<p class="mb-3 leading-relaxed">
		Provozovateli serveru, na kterém je aplikace umístěna a společnosti Google Ireland Limited v
		rozsahu přihlašovací služby. Nikomu dalšímu je nepředáváme ani neprodáváme. Část zpracování
		probíhá mimo EU, a to na základě standardních smluvních doložek schválených Evropskou komisí.
	</p>

	<h2 class="mt-8 mb-2 text-lg font-semibold">Jak dlouho je uchováváme</h2>
	<p class="mb-3 leading-relaxed">
		Po dobu, kdy váš účet existuje, a po jeho zrušení ještě 30 dní. Serverové logy mažeme po 3
		měsících.
	</p>

	<h2 class="mt-8 mb-2 text-lg font-semibold">Cookies</h2>
	<p class="mb-3 leading-relaxed">
		Používáme jen technickoé cookies, které vás udržují přihlášené, které dle zákona souhlas
		nevyžadují.
	</p>

	<h2 class="mt-8 mb-2 text-lg font-semibold">Vaše práva</h2>
	<p class="mb-3 leading-relaxed">
		Máte právo na přístup ke svým údajům, jejich opravu nebo výmaz, na omezení zpracování, na
		přenositelnost údajů a právo vznést námitku proti zpracování založenému na oprávněném zájmu.
		Stačí napsat na <strong class="font-semibold">cachu[zavináč]jeme.cz</strong>.
	</p>
	<p class="mb-3 leading-relaxed">
		Můžete také podat stížnost u Úřadu pro ochranu osobních údajů, <a
			class="underline"
			href="https://uoou.gov.cz"
		>
			uoou.gov.cz
		</a>.
	</p>
</div>
<Footer />
