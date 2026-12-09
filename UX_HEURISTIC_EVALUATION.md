# „Vindica“ naudotojo sąsajos euristinis vertinimas

## Metodika

Vertinimą atliko vienas ekspertas, naudodamasis esamo Kotlin ir Jetpack Compose projekto kodo peržiūra ir scenarijais Android 11 (API 30) emuliatoriuje. Tikrinta navigacija iš pradžios, išrašo ir operacijų peržiūra, įvedimo formos, mėnesio ir metų ataskaitos, archyvas, temos ir Android failų rinkiklis. Naudotas jau įkeltas sintetinis banko išrašas su 204 operacijomis ir esama išsaugota sesija. Vertinant atskirai pažymėta ekrane stebėta elgsena, statinė kodo peržiūra ir automatinių testų įrodymai. Sunkumo skalė: 0 – problemos nėra; 1 – kosmetinė; 2 – nedidelė; 3 – reikšminga; 4 – kritinė. Vertinant atsižvelgta į poveikį, pasikartojimą ir galimybę tęsti užduotį. Vienam radiniui suteiktas vienas sunkumo lygis, net jei jam taikomos kelios euristikos. Kritinių problemų šioje imtyje nenustatyta.

Prieš pataisas peržiūrėta vieno modulio „:app“ sandara. Programos navigacija ir būsenų koordinavimas yra kataloge app, langai – feature, bendrieji Compose komponentai ir tema – ui, skaičiavimai – domain, o Room saugykla ir importo veiksmai – data. Tai leido atskirti vizualinius pataisymus nuo skaičiavimų ir saugojimo veiksmų.

Peržiūrėti langai: pradinė finansų apžvalga, įrašų ir importų sąrašas, išrašo detalės, operacijos redagavimas, importo pradžia ir sistemos failų rinkiklis, mėnesiai ir pajamų bei išlaidų detalės, metų meniu, diagramų ir didžiausių išlaidų bei rekomendacijų ekranai, sesijos išsaugojimo dialogas, archyvas ir išsaugotų duomenų ekrano atitikmenys, nustatymai, sąskaitų sąrašas ir forma.

WCAG 2.2 AA kriterijai taikyti kaip tekstinio kontrasto ir sąveikos vertinimo atskaitos taškai. Įprastam tekstui remtasi 4,5:1 riba. Material gairių 48 dp lietimo tikslas atskiras nuo WCAG 2.5.8 minimalaus taikinio kriterijaus, kurio matavimo vienetas yra CSS pikseliai. Santykiai apskaičiuoti pagal WCAG santykinį sRGB skaisčio metodą, įvertinant konkrečias programos spalvų poras. Vienas emuliatorius ir kodo peržiūra nepatvirtina visos programėlės atitikties WCAG.

## Dešimt Nielseno euristikų

- **1. Sistemos būsenos matomumas** – Raudona, geltona ir žalia būsenos jau turėjo tekstinius pavadinimus; aptikti peržiūros ir archyvo įkėlimo trūkumai (P03, P07).
- **2. Sistemos ir realaus pasaulio atitikimas** – „Pajamos“, „Išlaidos“, lokalizuotos datos ir sumos atitiko finansų žodyną. Paaiškinta, ką išsaugo sesija (P08).
- **3. Naudotojo kontrolė ir laisvė** – Importo ir sesijos patvirtinimuose jau buvo atšaukimo galimybė. Pridėta neįrašytos formos apsauga (P02).
- **4. Nuoseklumas ir standartai** – Programėlės antraštė ir grįžimo veiksmas jau nuoseklūs; suvienodinta sistemos juostų išvaizda, antraščių semantika ir kortelių eilės (P01, P09).
- **5. Klaidų prevencija** – Importui jau reikėjo patvirtinti duomenis. Finansinėms formoms pridėta vietinė validacija ir keitimų atmetimo patvirtinimas (P02, P04).
- **6. Atpažinimas vietoje įsiminimo** – Laikotarpiai ir būsenos aiškiai įvardyti. Importo peržiūra atveriama matomoje vietoje, o diagramos ir pagalba nurodo tolesnį veiksmą (P03, P06, P08).
- **7. Lankstumas ir naudojimo efektyvumas** – Ataskaitose jau buvo sąskaitos filtras. Pridėta operacijų paieška (P05).
- **8. Estetiškas ir minimalistinis dizainas** – Išlaikyta esama „Vindica“ spalvų paletė ir vietinė Inter tipografija. Sulygintas dviejų kortelių aukštis kiekvienoje eilėje (P09).
- **9. Klaidų atpažinimas, diagnozavimas ir taisymas** – Išrašo būsenos detalės jau padėjo rasti importo klaidą. Nauji klaidų tekstai pateikiami prie formos lauko, o archyvo klaida turi pakartojimo veiksmą (P04, P07).
- **10. Pagalba ir dokumentacija** – Nustatymuose įdėta trumpa pagalba trims pagrindiniams scenarijams (P08).

## Penki vizualinio dizaino principai

- **Kontrastas** – Pasirinkto mėnesio tekstas tamsioje temoje ant Palm Leaf fono pakeistas iš Porcelain (2,86:1) į Onyx (6,12:1). Sistemos juostų piktogramos susietos su pasirinkta tema.
- **Pasikartojimas** – Naudojami esami Material 3 komponentai, centralizuota Inter hierarchija ir bendras įkėlimo komponentas. Būsenos išlaiko ir žodinę reikšmę.
- **Lygiavimas** – Vienoje pradinio lango eilėje esančios kortelės turi bendrą aukštį. Laikotarpio pavadinimo ir būsenos lygiavimas išlaikytas.
- **Grupavimas** – Klaidos ir formato pavyzdžiai pateikiami greta atitinkamo lauko, o paieška su rezultatu ir išvalymu – vienoje kortelėje.
- **Balta erdvė** – Išsaugoti esami pradinio lango tarpai. Mėnesių diagrama turi pagal plotį sudaromas eiles, kad valdikliai turėtų vietos.

## Septyni Donaldo Normano principai

- **Atrandamumas** – Sąrašo pradžioje matoma paieška, nustatymuose – pagalba.
- **Grįžtamasis ryšys** – Peržiūros suvestinė iškeliama į matomą vietą; įkėlimo pranešimai turi Polite gyvosios srities semantiką.
- **Konceptualusis modelis** – Pagalba atskiria importo eigą, ataskaitų sąveiką ir archyvo momento kopiją.
- **Veikimo galimybės** – Aiškiai suformuluoti paliečiami veiksmai, diagramos parinktis suprantama iš instrukcijos ir aktyvios būsenos.
- **Indikatoriai** – Išsaugoti raudoni, geltoni ir žali indikatoriai su žodinėmis etiketėmis; sustiprintas pasirinkto mėnesio kontrastas.
- **Atitikimas** – Mygtukas „Peržiūrėti“ veda iki importo suvestinės, pasirinkta diagramos kategorija ar mėnuo atitinka rodomas operacijas.
- **Apribojimai** – Netaisyklingų formų įrašymas ribojamas, o išeinant iš pakeistos formos reikia patvirtinti atmetimą.

## Iki vertinimo tinkamai įgyvendinti sprendimai

Prieš vertinimą programėlė jau turėjo nuoseklų „VINDICA“ antraštės raštą, Inter tipografiją, lengvai atpažįstamą finansų žodyną, tekstu pažymėtas būsenas, mėnesių ir metų grupavimą, importo validaciją, sesijos išsaugojimo patvirtinimą ir sąskaitos filtrą. Šie sprendimai išlaikyti.

## Problemų registras

| ID | Ekranas | Principas | Pastebėtas trūkumas ir poveikis | Sunkumas | Pakeitimas | Būsena |
| --- | --- | --- | --- | --- | --- | --- |
| P01 | Tamsios temos ekranai ir metinės diagramos aktyvus mėnuo | N4; kontrastas; Norman signifiers | Android būsenos piktogramos galėjo likti tamsios įjungus tamsią programėlės temą. Pasirinkto mėnesio etiketė naudojo šviesų tekstą ant Palm Leaf fono, todėl pasirinkimo informacija buvo sunkiai įskaitoma. | 3 | Sistemos juostų stilius susietas su faktine programėlės tema. Aktyvus mėnuo naudoja Onyx tekstą ir stulpelį ant Palm Leaf. | Pataisyta. Tamsiame nustatymų lange vizualiai patikrintos Android sistemos juostos piktogramos. Aktyvus mėnuo parodytas emuliatoriuje, kontrasto santykis patikrintas iš temos spalvų. |
| P02 | Operacijos redagavimas ir naujos sąskaitos forma | N3, N5; Norman feedback ir constraints | Atgal veiksmas nutraukdavo operacijos redagavimą ar sąskaitos formą be įspėjimo. Netyčia grįžus į ankstesnį langą duomenis reikėdavo įvesti iš naujo. | 3 | Pakeitus laukus, grįžtant rodomas pasirinkimas tęsti ar atmesti pakeitimus. Laukiant atliekamo įrašymo, atgal veiksmas laikinai išjungiamas. | Pataisyta. Instrumentinis testas patvirtino sąskaitos formos tęsimą ir atmetimą. Operacijos formoje naudojamas tas pats grįžimo dialogas, o neįrašytos operacijos scenarijus atskiru testu nepereitas. |
| P03 | Banko išrašo importo peržiūra | N1, N6; Norman feedback ir mapping | Paspaudus peržiūros mygtuką rezultatas atsirasdavo žemiau esančiame sąraše. Vieta ekrane nesikeisdavo, tad naudotojas galėjo nepastebėti suvestinės ar patvirtinimo mygtuko. | 3 | Parengus peržiūrą sąrašas paslenkamas iki jos antraštės. Suvestinė pažymėta kaip mandagiai pranešama prieinamumo sritis. | Pataisyta kode. Importo peržiūros duomenys patikrinti saugyklos testu. Slinkimą būtina patvirtinti sėkmingai grįžus iš sistemos failų rinkiklio. |
| P04 | Sumos ir pradinio likučio įvedimas | N5, N9; Norman constraints | Netinkama suma, data ar valiuta paaiškėdavo paspaudus „Įrašyti“. Trumpas bendras pranešimas ne visada leisdavo suprasti, kurį lauką pataisyti. | 2 | Prie konkretaus lauko rodomas klaidos tekstas ir formato pavyzdys. Patvirtinimo mygtukas prieinamas įvedus tinkamas reikšmes. | Pataisyta. Netinkamos datos tekstas ir išjungtas įrašymas patvirtinti instrumentiniu testu. Sumos ir valiutos atvejai patikrinti per validacijos kodą. |
| P05 | Banko išrašo operacijos, laikotarpio operacijos, sesijos operacijos | N7; Norman discoverability | 204 sintetinių operacijų išraše norimo įrašo reikėjo ieškoti slenkant. Sąrašuose trūko paieškos pagal aprašymą, kategoriją ar datą. | 2 | Įdėtas paieškos laukas, atitikmenų skaičius, nulinio rezultato paaiškinimas ir paieškos išvalymas. | Pataisyta ir patikrinta emuliatoriuje išrašo ir mėnesio išlaidų ekranuose. Nulinė paieškos būsena ir užklausos atkūrimas patikrinti išraše. |
| P06 | Metinė vizualizacija ir išsaugota metinė vizualizacija | N6; Norman affordances, signifiers ir mapping | Iš diagramos išvaizdos sunku suprasti, kad palietus kategoriją arba mėnesį žemiau atsiranda jo operacijos. Šeši mėnesio valdikliai siauresniame ekrane galėjo būti mažesni už 48 dp Material rekomendaciją. | 2 | Pridėtos trumpos naudojimo nuorodos. Vienoje eilėje rodomų mėnesių skaičius priklauso nuo turimo pločio, atsižvelgiant į 48 dp tikslą. | Pataisyta. Emuliatoriuje pasirinkus 11 parodyta „lapkritis · 2 956,67 €“. Pagal 48 dp išdėstymo taisyklę poskyris patikrintas kode. |
| P07 | Išsaugotos sesijos atvėrimas ir kitos įkėlimo būsenos | N1, N9; Norman feedback | Pagal programos kodą sesijos atvėrimo klaida palikdavo „Atveriama…“ būseną ir trumpą pranešimą. Perskaičiuojant ataskaitą ir kraunant kai kuriuos sąrašus informacija buvo nepakankamai aiški. | 2 | Sesijos klaida atvaizduojama nuolat su pakartojimo veiksmu. Įrašai, ataskaitos ir archyvas naudoja bendrą įkėlimo komponentą su prieinamumo pranešimu. | Pataisyta kode. Esamos sesijos atvėrimas patikrintas. Sugadintos sesijos klaida ir pakartojimo veiksmas atskirai nepaleisti, siekiant išsaugoti turimus duomenis. |
| P08 | Nustatymai ir tušti pradinio lango bei archyvo ekranai | N2, N6, N10; Norman conceptual model | Nustatymuose trūko trumpų instrukcijų. Tuščiame pradiniame lange iš pilko sesijos išsaugojimo mygtuko sunku suprasti, kada jis taps aktyvus. | 2 | Nustatymuose pridėta naudojimo pagalba apie importą, ataskaitas ir archyvą. Tuščiose būsenose nurodytas būdas atlikti kitą veiksmą. | Pataisyta. Pagalba atverta iš Nustatymų. Tuščiose būsenose pridėtos nuorodos patikrintos kodo peržiūra. |
| P09 | Pradinio lango kortelių eilės | N4, N8; lygiavimas ir balta erdvė | Kortelės vienoje eilėje galėjo turėti skirtingą aukštį dėl į kelias eilutes persikeliančių antraščių ir aprašymų. Tai matyti pradinėje ekrano nuotraukoje. | 1 | Vienos eilės kortelės užpildo bendrą aukštį. Aukštį ir toliau gali didinti ilgesnis tekstas. | Pataisyta. Palyginus pradžios nuotraukas matyti sutampančios kiekvienos kortelių eilės apačios. |
| P10 | Metinės rekomendacijos ir išsaugotos metinės rekomendacijos | N2; Norman konceptualusis modelis | Didžiausia sintetinio išrašo išlaidų grupė vadinama „Be kategorijos“. Tekstas siūlo peržiūrėti šią kategoriją, bet nepaaiškina, kad operacijoms dar nepriskirtos kategorijos. | 2 | Kai nekategorizuotos operacijos sudaro didžiausią išlaidų grupę, rekomendacijų ekrane paaiškinta etiketės reikšmė ir nurodyta, kur pasirinkti kategoriją. Esami rekomendacijų tekstai ir jų eiliškumas išsaugoti. | Pataisyta ir patikrinta tiesioginėje metinėje rekomendacijų ataskaitoje. Archyvo ataskaitoje naudojama ta pati kompozicija. |
| P11 | Sąskaitos forma, operacijos redagavimas ir paieška | N4; kontrastas; Norman signifiers | Fokusuoto lauko etiketė naudojo Palm Leaf spalvą. Ant šviesios Beige kortelės jos santykis buvo 2,40:1, todėl lauką buvo sunku perskaityti jį pildant. | 2 | Fokusuoto lauko etiketė ir apvadas naudoja esamas kontrastingas temos spalvas. Šviesioje temoje etiketės santykis su Beige kortele padidėjo iki 11,85:1. | Pataisyta ir patikrinta emuliatoriuje. Ekrano nuotraukose prieš ir po matyti, kaip kinta etiketė ir apvadas aktyviame lauke. |
| P12 | Metinė vizualizacija šviesioje temoje | N8; kontrastas; WCAG 1.4.11 | Neaktyvaus mėnesio Palm Leaf stulpelio ir šviesaus paviršiaus kontrastas yra 2,64:1. Lyginant mėnesius pagal stulpelių aukštį vaizdinė informacija sunkiau atskiriama, nors pasirinkus mėnesį galima perskaityti tikslią sumą. | 2 | Išlaikytas Palm Leaf užpildas ir pridėtas 1 dp temos teksto spalvos kontūras. Šviesioje temoje Carbon Black kontūro ir stulpelio foninio paviršiaus kontrastas yra 13,02:1. | Pataisyta antrojoje iteracijoje. Kontūrai matomi galutinėje diagramos nuotraukoje, santykis patikrintas pagal temos spalvas. |

## Ekranų palyginimai

| Ekranas | Prieš | Po | Ką galima palyginti |
| --- | --- | --- | --- |
| Pradinis langas | [Ekrano nuotrauka](docs/ux/pries/01-pradzia.png) | [Ekrano nuotrauka](docs/ux/po/01-pradzia.png) | Vienodos kiekvienos kortelių eilės apačios, išlaikyti tarpai ir pagrindiniai veiksmai. |
| Įrašų sąrašas | [Ekrano nuotrauka](docs/ux/pries/02-irasai.png) | [Ekrano nuotrauka](docs/ux/po/02-irasai.png) | Sintetinio išrašo ir laikotarpių tekstinės būsenos išlaikytos. |
| Išrašo detalės | [Ekrano nuotrauka](docs/ux/pries/03-israsas.png) | [Ekrano nuotrauka](docs/ux/po/03-israsas.png) | Prieš operacijų sąrašą atsirado paieškos laukas. |
| Paieška be rezultatų | — | [Ekrano nuotrauka](docs/ux/po/36-paieska-nera.png) | Nulinis rezultatas paaiškintas, galima išvalyti užklausą. |
| Operacijos redagavimas | [Ekrano nuotrauka](docs/ux/pries/04-koregavimas.png) | [Ekrano nuotrauka](docs/ux/po/04-koregavimas.png) | Palyginti operacijos sumos ir kategorijos valdikliai. |
| Importo pradžia | [Ekrano nuotrauka](docs/ux/pries/05-importas.png) | [Ekrano nuotrauka](docs/ux/po/05-importas.png) | Veiksmas įvardija abu palaikomus failų formatus. |
| Sistemos failų rinkiklis | [Ekrano nuotrauka](docs/ux/pries/06-failu-rinkiklis.png) | [Ekrano nuotrauka](docs/ux/po/06-failu-rinkiklis.png) | Matomas sintetinis CSV atsisiuntimo kataloge. |
| Mėnesių sąrašas | [Ekrano nuotrauka](docs/ux/pries/10-menesiai.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Mėnesio ataskaita | [Ekrano nuotrauka](docs/ux/pries/11-menesio-ataskaita.png) | [Ekrano nuotrauka](docs/ux/po/11-menesio-ataskaita.png) | Pajamų, išlaidų ir grynojo srauto sumos bei veiksmai. |
| Mėnesio išlaidų operacijos | [Ekrano nuotrauka](docs/ux/pries/12-islaidu-operacijos.png) | [Ekrano nuotrauka](docs/ux/po/12-islaidu-operacijos.png) | Po pakeitimo sąrašą galima filtruoti. |
| Mėnesio pajamų operacijos | [Ekrano nuotrauka](docs/ux/pries/13-pajamu-operacijos.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Metų sąrašas | [Ekrano nuotrauka](docs/ux/pries/14-metai.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Metų meniu | [Ekrano nuotrauka](docs/ux/pries/15-metu-meniu.png) | [Ekrano nuotrauka](docs/ux/po/15-metu-meniu.png) | Per jį atveriamos trys metų ataskaitos. |
| Metinė vizualizacija | [Ekrano nuotrauka](docs/ux/pries/16-diagrama.png) | [Ekrano nuotrauka](docs/ux/po/16-diagrama.png) | Po kategorijų antrašte pateikta sąveikos instrukcija. |
| Pasirinkto mėnesio rodinys | — | [Ekrano nuotrauka](docs/ux/po/37-pasirinktas-menuo.png) | Aktyvus mėnuo, jo suma ir kontrastingi neaktyvių stulpelių kontūrai. |
| Didžiausios metinės išlaidos | [Ekrano nuotrauka](docs/ux/pries/17-kategorijos.png) | [Ekrano nuotrauka](docs/ux/po/17-kategorijos.png) | Išlaikyti kategorijų pavadinimai ir sumos. |
| Metinės rekomendacijos | [Ekrano nuotrauka](docs/ux/pries/18-rekomendacijos.png) | [Ekrano nuotrauka](docs/ux/po/18-rekomendacijos.png) | Paaiškinta „Be kategorijos“ reikšmė. |
| Sesijos patvirtinimas | [Ekrano nuotrauka](docs/ux/pries/19-sesijos-patvirtinimas.png) | [Ekrano nuotrauka](docs/ux/po/19-sesijos-patvirtinimas.png) | Dialoge patikrinama tolesnė naudotojo kontrolė. |
| Išsaugotų įrašų sąrašas | [Ekrano nuotrauka](docs/ux/pries/20-archyvas.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Sesijos turinys | [Ekrano nuotrauka](docs/ux/pries/21-sesija.png) | [Ekrano nuotrauka](docs/ux/po/21-sesija.png) | Pasiekiamos išsaugotos operacijos ir ataskaitos. |
| Sesijos operacijos | [Ekrano nuotrauka](docs/ux/pries/22-sesijos-operacijos.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Sesijos mėnesio ataskaita | [Ekrano nuotrauka](docs/ux/pries/23-sesijos-menuo.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Sesijos mėnesio išlaidos | [Ekrano nuotrauka](docs/ux/pries/24-sesijos-islaidos.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Sesijos metų meniu | [Ekrano nuotrauka](docs/ux/pries/25-sesijos-metai.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Sesijos metinė vizualizacija | [Ekrano nuotrauka](docs/ux/pries/26-sesijos-diagrama.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Sesijos metinių išlaidų kategorijos | [Ekrano nuotrauka](docs/ux/pries/27-sesijos-kategorijos.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Sesijos metinės rekomendacijos | [Ekrano nuotrauka](docs/ux/pries/28-sesijos-rekomendacijos.png) | — | Pradinė emuliatoriaus nuotrauka. |
| Nustatymai | [Ekrano nuotrauka](docs/ux/pries/29-nustatymai.png) | [Ekrano nuotrauka](docs/ux/po/29-nustatymai.png) | Matomas naujas naudojimo pagalbos veiksmas. |
| Sąskaitos | [Ekrano nuotrauka](docs/ux/pries/30-saskaitos.png) | [Ekrano nuotrauka](docs/ux/po/30-saskaitos.png) | Išlaikytas kelias iki sąskaitos formos. |
| Naujos sąskaitos forma | [Ekrano nuotrauka](docs/ux/pries/31-saskaitos-forma.png) | [Ekrano nuotrauka](docs/ux/po/31-saskaitos-forma.png) | Įvedimo veiksmas priklauso nuo formos tinkamumo. |
| Sąskaitos forma su klaviatūra | [Ekrano nuotrauka](docs/ux/pries/32-klaviatura.png) | [Ekrano nuotrauka](docs/ux/po/32-klaviatura.png) | Galima patikrinti teksto ir lauko indikatoriaus matomumą. |
| Naudojimo pagalba | — | [Ekrano nuotrauka](docs/ux/po/34-pagalba.png) | Aprašytos importo, ataskaitų ir archyvo užduotys. |
| Programėlės tamsi tema | — | [Ekrano nuotrauka](docs/ux/po/33-tamsi.png) | Matomos šviesios Android sistemos juostos piktogramos. |

## Kodo pakeitimai

- **MainActivity.kt** – Sistemos juostų stilius parenkamas pagal faktinę temą.
- **app/VindicaApp.kt** – Saugūs ekrano įtraukiai, formos atmetimas, archyvo klaidos būsena, pagalba ir vienodas kortelių aukštis.
- **app/VindicaModel.kt** – Sąsajai pateikiamas sesijos įkėlimo klaidos identifikatorius.
- **ui/Controls.kt** – Bendras įkėlimo komponentas, slinkimo būsena ir antraščių semantika.
- **feature/LedgerScreens.kt** – Paieška, rezultatų būsena, formų validacija prie laukų ir fokusuotų laukų kontrastas.
- **feature/ImportScreen.kt** – Sąrašas paslenkamas iki peržiūros, suvestinė pažymėta gyva sritimi.
- **feature/Reports.kt** – Diagramos instrukcijos, mėnesių valdiklių išdėstymas, kontrastas, įkėlimas ir nekategorizuotų operacijų paaiškinimas.
- **feature/Saved.kt** – Archyvo įkėlimo ir tuščio sąrašo tekstai.
- **VindicaNavigationTest.kt** – Regresijos testas formos validacijai ir neįrašytų duomenų apsaugai.

## Pakartotinio vertinimo rezultatai ir ribos

- Sėkmingai įvykdyta `gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest`. Galutinis programėlės APK ir testų APK įdiegti atnaujinant esamas instaliacijas.
- Instrumentiniame paleidime Android 11 emuliatoriuje praėjo 5 testai. Testai tikrino pagrindines navigacijos kryptis, netinkamos datos paaiškinimą ir išėjimą iš pakeistos sąskaitos formos. Tęsiant redagavimą įvestas pavadinimas išliko, o atmetus pakeitimus grįžta į sąskaitų sąrašą.
- Sintetinis CSV importuotas izoliuotame saugyklos teste, kuriame taip pat patikrintos kategorijos taisyklės esamoms ir būsimoms to paties gavėjo operacijoms. XLSX teste patikrinti klaidingas failas, netinkamų stulpelių peržiūra, pataisytas importas ir perėjimai tarp klaidos, apdorojimo ir parengties būsenų.
- Tame pačiame XLSX teste sukurta sesija. Patikrinta išsaugota operacija, jos kategorija, metinės išlaidos ir pradinio XLSX failo kopijos baitų tapatumas. Bandyme naudota izoliuota Room duomenų bazė.
- Rankiniu būdu atvertas 204 operacijų sintetinis išrašas. Įvedus užklausą „ZZZVindicaUX“ parodyta tuščia rezultato būsena. Išvalius užklausą originalios operacijos vėl matomos.
- Lapkričio mėnesio ataskaitoje prieš ir po pakeitimų sutapo pajamos (2 373,29 EUR), išlaidos (2 956,67 EUR) ir grynasis srautas (−583,38 EUR). 2026 m. diagramoje sutapo grynasis srautas (−520,83 EUR).
- Nustatymuose atidaryta nauja naudojimo pagalba. Pradinio lango nuotraukoje po pakeitimų abi kiekvienos kortelių eilės apačios sutampa.
- Mėnesio diagramos pasirinkimas patikrintas 11 mėnesiui: pasirodė „lapkritis · 2 956,67 €“. Tamsios programėlės temos nustatymuose vizualiai patikrintos šviesios Android sistemos juostos piktogramos.
- Rankiniu būdu atvertas sesijos išsaugojimo dialogas, veiksmas atšauktas, o archyve atverta anksčiau išsaugota 204 operacijų sesija. Nauja sesija sėkmingai sukurta automatiniame saugyklos teste.
- Android failų rinkiklyje sintetinis CSV matomas kortelių ir sąrašo režimu. Kelis kartus pasirinkus failą rinkiklis liko atvertas. Automatinio slinkimo iki importo peržiūros ir importo patvirtinimo iš rinkiklio tiesiogiai pakartoti nepavyko. CSV ir XLSX importo logika patikrinta izoliuotuose emuliatoriaus testuose.
- Rekomendacijų ekrane po pakeitimų matomas „Be kategorijos“ paaiškinimas. Sąskaitos formos nuotraukoje su atverta klaviatūra matoma kontrastinga aktyvaus lauko etiketė ir apvadas.
- Bandymų imtis apima vieną emuliatorių. TalkBack, skirtingi gamintojų įrenginiai ir visi skirtingų teksto mastelių deriniai nepereiti. Prieinamumo semantika ir likusios retesnės būsenos įvertintos iš kodo.

## Išvados

Užregistruota 12 naudojamumo problemų: 3 reikšmingos, 8 nedidelės ir 1 kosmetinė. Didžiausias prioritetas skirtas neįrašytų duomenų apsaugai, importo peržiūros grįžtamajam ryšiui ir kontrastui. Taisymai sutelkti į sąsają. Kategorijų priskyrimo algoritmas, finansiniai skaičiavimai, Room schema ir išsaugojimo saugykla išlaikyti. Ankstesniame skyriuje išvardytos bandymų ribos apibrėžia, kurias išvadas patvirtina tik kodo peržiūra.

## Šaltiniai

- [Nielsen Norman Group, 10 Usability Heuristics for User Interface Design](https://www.nngroup.com/articles/ten-usability-heuristics/)
- [W3C, Web Content Accessibility Guidelines 2.2](https://www.w3.org/TR/WCAG22/)
- [Android Developers, Make apps more accessible](https://developer.android.com/guide/topics/ui/accessibility/apps)
- [Donald Norman, The Design of Everyday Things, revised and expanded edition](https://jnd.org/books/the-design-of-everyday-things-revised-and-expanded-edition/)
- [Robin Williams, The Non-Designer’s Design Book, 4th edition](https://www.pearson.com/en-us/subject-catalog/p/Williams-Non-Designer-s-Design-Book-The-4th-Edition/P200000000691?view=educator)
