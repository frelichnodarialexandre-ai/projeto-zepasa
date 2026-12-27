#!/usr/bin/env python3
"""
Rich, cohesive, scientifically grounded corporate-horror lore for Projeto Zepasa
across all 8 supported languages (pt, en, es, ru, fr, de, it, ja).

Canon Timeline (Complexo Industrial Zepasa — Planta 04):
- Three legitimate divisions under one roof: 24k Gold Watches, Liquid Nitrogen (-196°C),
  and CO2-protected Supercomputers.
- Secret Subsoil Project (Projeto K-Pg / Diretor de Inovação Dr. Arthur Mendonça &
  Dra. Elena Vasconcelos): irradiating mineral-matrix fossils inside vacuum chambers using
  reptilian DNA splices from Upper Floor venomous snakes -> photophobic radioactive mutants.
- Collapse of Nov 14, 02:14 AM: Chamber #02 breach -> power surge fries mainframes ->
  automatic 9-ton CO2 flood kills crouching technicians -> panic evacuation opens snake
  terrariums & bursts liquid N2 pipes (weakening concrete slabs, freezing nearby snakes) ->
  substation blackout stops drainage pumps -> groundwater + chemicals + emergency Portland
  cement bags form opaque "Água-Cimento" -> Police cordon off Ground Floor as "Risco Químico".
"""

LORE_PACKS = {
    "pt": {
        "btn_dossier": "DOSSIÊ ZEPASA (HISTÓRIA — %d/%d)",
        "dossier_title": "DOSSIÊ CONFIDENCIAL — PLANTA 04 ZEPASA",
        "dossier_prologue_hdr": "━━━ BRIEFING DA OPERAÇÃO (02:00 AM) ━━━",
        "dossier_prologue_body": (
            "Há seis anos, a Planta 04 da megacorporação Zepasa foi lacrada da noite para o dia sob o rótulo "
            "oficial de \"Risco Químico Nível 4\". Nenhuma perícia independente jamais teve autorização para entrar.\n\n"
            "O que o público sabe: o complexo produzia relógios de ouro 24k, estocava toneladas de nitrogênio "
            "líquido e montava supercomputadores militares.\n"
            "O que o submundo descobriu: lá dentro ficaram milhões em cofres abandonados, mainframes intactos "
            "e algo escondido no Subsolo que vale uma fortuna no mercado negro.\n\n"
            "A polícia patrulha apenas o Térreo tomado pelo mato — ninguém tem coragem de subir aos pisos "
            "condenados ou descer as escadas do Subsolo. Encontre os terminais preservados para descobrir "
            "o que realmente aconteceu às 02:14 daquela madrugada."
        ),
        "dossier_files_hdr": "\n━━━ ARQUIVOS RECUPERADOS (%d / %d) ━━━",
        "dossier_locked": "🔒 [ARQUIVO BLOQUEADO] %s — Encontre este terminal na fábrica",
        "dossier_read_btn": "📄 %s — %s",
        "dossier_close": "FECHAR DOSSIÊ",

        "lore_0_title": "Auditoria Interna: As Três Fachadas",
        "lore_0_div": "CONTROLADORIA CENTRAL // CONFIDENCIAL",
        "lore_0_meta": "DATA: 28/10/2019  |  AUTOR: Auditoria #09  |  SETOR: Administração",
        "lore_0_body": (
            "RELATÓRIO DE INCONFORMIDADE — COMPLEXO ZEPASA PLANTA 04\n\n"
            "Nossa operação industrial gera US$ 1,4 bilhão/ano por meio de três divisões legítimas no mesmo prédio:\n"
            "  1. DIVISÃO DE RELÓGIOS: cofres de cronômetros em ouro 24k e microengrenagens suíças.\n"
            "  2. DIVISÃO DE GÁS NITROGÊNIO: importação e estocagem criogênica de N2 líquido (-196°C).\n"
            "  3. DIVISÃO DE SUPERCOMPUTADORES: salas limpas com supressão automática a gás CO2.\n\n"
            "ANOMALIA CRÍTICA DETECTADA:\n"
            "Nos últimos 14 meses, 42 toneladas de Nitrogênio Líquido e 18,4 MWh/mês desapareceram sem nota fiscal. "
            "O rastro dos dutos desce por um poço de carga não listado na planta da prefeitura — diretamente para "
            "o Subsolo B2, cuja chave de acesso pertence exclusivamente ao Diretor de Inovação, Dr. Arthur Mendonça.\n\n"
            "[ADENDO DA DIRETORIA — 30/10]: Auditoria arquivada por ordem executiva. Não investigar o Subsolo."
        ),
        "lore_0_hint": "MAPA DE COFRES: Relógios de ouro 24k estocados na Ala Sudoeste dos Andares Superiores.",

        "lore_1_title": "Gravação B2: \"Dinheiro. Fama. História.\"",
        "lore_1_div": "PROJETO K-PG // SIGILO ÔMEGA",
        "lore_1_meta": "DATA: 12/11/2019 23:41  |  GRAVADOR DE MESA — SALA B2  |  ÁUDIO INTEGRAL",
        "lore_1_body": (
            "[RUÍDO DE VENTILADORES DE VÁCUO AO FUNDO — ESTALOS LEVES DE CONTADOR GEIGER]\n\n"
            "[DRA. ELENA VASCONCELOS]: \"Arthur, olhe a espectrometria da Câmara #02! A irradiação pesada nos fósseis "
            "não está reconstruindo os cromossomos originais. Os enxertos de DNA ofídico aceleraram uma mutação "
            "aberrante. Os espécimes estão com 4,8 Sieverts/hora na epiderme, sem pálpebras e reagindo com fúria "
            "a qualquer som acima de 40 decibéis!\"\n\n"
            "[DR. ARTHUR MENDONÇA — CHEFE DE INOVAÇÃO]: \"Eles respiram. Eles caçam. A primeira linhagem pré-histórica "
            "viva em 66 milhões de anos está atrás daquele vidro blindado.\"\n\n"
            "[DRA. ELENA]: \"Isso não são dinossauros, Arthur! São abominações deformadas que apodrecem de radiação "
            "por dentro! Se uma trava falhar, esse complexo inteiro vira um túmulo! Por que arriscar tudo nisso?!\"\n\n"
            "[SILÊNCIO DE 4 SEGUNDOS — SOM DE PASTA SE FECHANDO]\n\n"
            "[DR. ARTHUR MENDONÇA]: \"Dinheiro. Fama. História.\"\n"
            "[FIM DA GRAVAÇÃO — ARQUIVO MARCADO PARA EXCLUSÃO PERMANENTE]"
        ),
        "lore_1_hint": "MAPA DE COFRES: Câmaras a Vácuo seladas atrás da porta 'LABORATÓRIO' no Subsolo.",

        "lore_2_title": "Caixa-Preta: A Madrugada das 02:14",
        "lore_2_div": "DIVISÃO DE SUPERCOMPUTADORES // LOG DE FALHA",
        "lore_2_meta": "DATA: 14/11/2019 02:14  |  MAINFRAME ZEP-9000  |  REGISTRO AUTOMÁTICO",
        "lore_2_body": (
            "REGISTRO ININTERRUPTO DE COLAPSO — TURNO DA MADRUGADA\n\n"
            "  02:14:03 — Pulso gama de 14,2 Sv na Câmara a Vácuo #02. Travas magnéticas do Subsolo corrompidas.\n"
            "  02:14:09 — Sensor acústico B2 registra estilhaçamento de vidro temperado e gritos humanos.\n"
            "  02:14:15 — Subsolo drena 340% da carga da subestação tentando reativar portas de contenção.\n"
            "  02:14:19 — Sobrecarga frita os supercomputadores nos Andares Superiores; incêndio elétrico detectado.\n"
            "  02:14:22 — Protocolo automático libera 9 TONELADAS de Gás CO2 puro nos andares altos.\n"
            "  02:16:04 — [PERÍCIA INTERNA]: O CO2 é invisível, sem cheiro e 1,53x mais denso que o ar. "
            "Formou um bolsão letal de 1,3 metro rente ao piso. Os 7 engenheiros que se agacharam para fugir "
            "da fumaça perderam a consciência em silêncio.\n\n"
            "PROTOCOLO DE SOBREVIVÊNCIA: NUNCA SE AGACHE EM VAZAMENTOS DE CO2 — FIQUE DE PÉ OU SUBA EM CAIXAS!"
        ),
        "lore_2_hint": "MAPA DE COFRES: Fósseis Raros de alto valor trancados no Fosso Profundo ao Sul do Subsolo.",

        "lore_3_title": "Ala Norte: Cobras e Ruptura de N2 (-196°C)",
        "lore_3_div": "DIVISÃO DE CRIOGENIA & BIOTÉRIO",
        "lore_3_meta": "DATA: 14/11/2019 02:18  |  AUTOR: Eng. Ricardo Teles  |  MENSAGEM INTERROMPIDA",
        "lore_3_body": (
            "\"SE ALGUÉM DA MANUTENÇÃO LER ISSO, NÃO SUBA CARREGADO PELO CORREDOR NORTE!\"\n\n"
            "Quando o alarme de CO2 disparou, a equipe do biotério largou tudo e correu — deixando abertos "
            "os terrários das serpentes peçonhentas usadas como doadoras de sequência genética para o Subsolo. "
            "Dezenas de cobras se espalharam pelos cantos quentes e debaixo da névoa baixa.\n\n"
            "Pior: a vibração da explosão rompeu as válvulas principais de Nitrogênio Líquido (-196°C). "
            "O choque térmico trincou o concreto armado por dentro. Eu vi o operador Jonas dar dois passos "
            "com uma caixa de ferramentas sobre uma laje congelada... ouviu-se poeira, dois estalos metálicos "
            "e o chão simplesmente sumiu sob os pés dele até o Térreo.\n\n"
            "NOTA DE CAMPO: O frio extremo do N2 paralisa as cobras (sangue frio), mas corta pela metade "
            "a resistência do piso. Largue ou arremesse peso antes de cruzar lajes rachadas!"
        ),
        "lore_3_hint": "ALERTA ESTRUTURAL: Lajes perto do gelo de N2 desabam facilmente acima de 12–18 kg.",

        "lore_4_title": "Subsolo: A Armadilha da \"Água-Cimento\"",
        "lore_4_div": "ENGENHARIA SUBTERRÂNEA // ALERTA",
        "lore_4_meta": "DATA: 14/11/2019 02:29  |  AUTOR: Eng. Ricardo Teles  |  ÚLTIMA TRANSMISSÃO",
        "lore_4_body": (
            "RELATÓRIO DE CONTENÇÃO FRACASSADA — NÍVEL -7m\n\n"
            "A diretoria mandou 80 paletes de pó de cimento Portland para concretarmos o laboratório do "
            "Dr. Mendonça caso algo desse errado. Não deu tempo. Às 02:23 a energia geral caiu e as bombas "
            "de drenagem desligaram para sempre.\n\n"
            "A água ácida do lençol freático, os reagentes vazados das cubas e toneladas de pó de cimento "
            "solto se misturaram num mar cinzento, denso e 100% opaco. No feixe da lanterna parece um "
            "contra-piso de concreto seco — mas é uma armadilha líquida radioativa. Quem avança além das "
            "bordas rasas afunda sem chance de puxar o pé de volta.\n\n"
            "As goteiras do teto também estão fechando curto nos painéis e queimando os terminais intactos. "
            "A escada principal já está soltando poeira do teto — se ela desabar, só sobra a escada de serviço "
            "no canto Noroeste."
        ),
        "lore_4_hint": "ROTA DE FUGA: Escada de Serviço Alternativa no canto Noroeste do Subsolo nunca desaba.",

        "lore_5_title": "Diretriz Policial: Acordo \"Risco Químico\"",
        "lore_5_div": "COMANDO DE CONTENÇÃO EXTERNA // RESTRITO",
        "lore_5_meta": "DATA: 19/11/2019  |  DESTINO: Cabo Marcos Ferreira (Patrulha Térreo)",
        "lore_5_body": (
            "ORDEM DE SERVIÇO Nº 412 — PERÍMETRO ZEPASA PLANTA 04\n\n"
            "Conforme determinação do gabinete após reunião com o conselho jurídico da Zepasa, o complexo "
            "permanecerá interditado indefinidamente sob a classificação oficial de \"Risco Químico Industrial\".\n\n"
            "INSTRUÇÕES RÍGIDAS À GUARNIÇÃO:\n"
            "  1. Patrulhar EXCLUSIVAMENTE o Térreo. Prisão imediata para qualquer invasor ou saqueador.\n"
            "  2. PROIBIDO SOB PENA DE CORTE MARCIAL descer ao Subsolo ou subir aos andares superiores.\n"
            "  3. Ignorar ruídos, rugidos ou interferências de rádio vindos abaixo do nível do solo.\n\n"
            "[ANOTAÇÃO À MÃO DO CABO FERREIRA NO VERSO]:\n"
            "\"Semana passada um invasor saiu correndo da escada do Subsolo gritando. Juro por Deus que vi "
            "dois olhos amarelos enormes subindo atrás dele no escuro... mas a coisa freou na boca da escada "
            "quando sentiu o vento frio e a luz do Térreo, e recuou para baixo. O que a Zepasa enterrou ali?\""
        ),
        "lore_5_hint": "EXTRAÇÃO: A van de fuga aguarda no pátio frontal (Sul do Térreo — fora da rota policial).",

        "lore_6_title": "Laudo Biológico: Espécimes K-Pg",
        "lore_6_div": "LABORATÓRIO DE PALEOGENÉTICA B2 // RESTRITO",
        "lore_6_meta": "DATA: 13/11/2019 19:05  |  AUTOR: Dra. Elena Vasconcelos  |  NOTAS FINAIS",
        "lore_6_body": (
            "ANOTAÇÕES DE CAMPO — CÂMARAS A VÁCUO #01 A #03 (SUBSOLO PROFUNDO)\n\n"
            "Documentando o comportamento dos espécimes caso eu não saia viva do plantão de hoje:\n\n"
            "• FOTOFOBIA EXTREMA: A radiação atrofiou as membranas oculares. Seus olhos brilham em verde-amarelo "
            "no escuro absoluto, mas a claridade e o ar limpo do Térreo lhes causam dor neurológica aguda — "
            "jamais atravessam o topo das escadas.\n"
            "• CAÇA ACÚSTICA: Respondem instantaneamente a passos na lama, gritos no microfone, cliques de "
            "Contador Geiger e, sobretudo, ao estrondo de descompressão (\"PSSSHHH!\") ao romper um lacre a vácuo.\n"
            "• CAMPO ELETROMAGNÉTICO: A massa radioativa nos ossos interfere em circuitos próximos — quando "
            "sua lanterna começar a piscar e o rádio chiar sem motivo, CORRA. Um deles está a menos de 12 metros."
        ),
        "lore_6_hint": "DICA TÁTICA: Desligue o Geiger quando não precisar e use o Térreo para quebrar perseguições.",

        "lore_7_title": "Bilhete do Bando Anterior (\"Corvo\")",
        "lore_7_div": "GRAVADOR ABANDONADO // SALA DE EQUIPAMENTOS",
        "lore_7_meta": "DATA: 11 DIAS ATRÁS  |  AUTOR: \"Corvo\" (Equipe Fantasma)  |  MANCHADO DE SANGUE",
        "lore_7_body": (
            "\"Se outro bando invadiu depois da gente e achou esta sala, leia rápido antes que a polícia faça a ronda:\n\n"
            "1. Os relógios de ouro 24k valem ouro puro, mas alguns têm micro-alarme anti-furto — se deixar cair "
            "no chão, o apito acorda o prédio inteiro.\n"
            "2. Os computadores preservados pagam bem e têm os mapas dos cofres, mas puxam energia da rede velha "
            "(as luzes piscam e o cooler faz barulho). Não deixem goteira cair neles.\n"
            "3. Só achamos UM Contador Geiger nessa mesa. O Lucas esqueceu o dele ligado lá embaixo... "
            "o clique atraiu o bicho maior do fosso direto na nuca dele.\n"
            "4. Os fósseis lá no fundo valem mais de R$ 20 mil cada, mas são pesados e racham fácil — carreguem em dupla.\n\n"
            "Eu vou tentar a escada do Noroeste. Se a nossa van não estiver lá fora, não fomos nós que escapamos.\""
        ),
        "lore_7_hint": "EQUIPAMENTO: A mesa ao lado guarda o único Contador Geiger, Lanterna Tática e Filtros P3."
    },

    "en": {
        "btn_dossier": "ZEPASA DOSSIER (LORE — %d/%d)",
        "dossier_title": "CLASSIFIED DOSSIER — ZEPASA PLANT 04",
        "dossier_prologue_hdr": "━━━ OPERATION BRIEFING (02:00 AM) ━━━",
        "dossier_prologue_body": (
            "Six years ago, Zepasa Megacorp's Plant 04 was sealed overnight under an official \"Level 4 Chemical "
            "Hazard\" order. No independent inspector was ever allowed past the perimeter.\n\n"
            "What the public knows: the complex manufactured 24k gold watches, stored tons of liquid nitrogen, "
            "and built defense-grade supercomputers.\n"
            "What the underworld discovered: millions in gold vaults, intact mainframes, and something buried "
            "in the Subsoil worth a fortune on the black market.\n\n"
            "Police patrol only the overgrown Ground Floor — no officer dares climb to the condemned upper slabs "
            "or descend the Subsoil stairs. Power on preserved terminals to uncover what truly happened at 02:14 AM."
        ),
        "dossier_files_hdr": "\n━━━ RECOVERED ARCHIVES (%d / %d) ━━━",
        "dossier_locked": "🔒 [LOCKED FILE] %s — Locate this terminal inside the plant",
        "dossier_read_btn": "📄 %s — %s",
        "dossier_close": "CLOSE DOSSIER",

        "lore_0_title": "Internal Audit: The Three Fronts",
        "lore_0_div": "CENTRAL COMPTROLLER // CONFIDENTIAL",
        "lore_0_meta": "DATE: 2019-10-28  |  AUTHOR: Audit Unit #09  |  SECTOR: Administration",
        "lore_0_body": (
            "DISCREPANCY REPORT — ZEPASA INDUSTRIAL COMPLEX PLANT 04\n\n"
            "Our plant generates $1.4B/year through three legitimate divisions under one roof:\n"
            "  1. WATCH DIVISION: 24k gold luxury chronometers & Swiss-grade micro-gears.\n"
            "  2. NITROGEN DIVISION: bulk import and cryogenic storage of liquid N2 (-196°C).\n"
            "  3. SUPERCOMPUTER DIVISION: cleanrooms guarded by automated CO2 fire suppression.\n\n"
            "CRITICAL ANOMALY:\n"
            "Over 14 months, 42 metric tons of Liquid Nitrogen and 18.4 MWh/month vanished off the books. "
            "Pipe traces descend an unlisted freight shaft directly to Subsoil B2 — restricted exclusively "
            "to Head of Innovation Dr. Arthur Mendonça.\n\n"
            "[BOARD ADDENDUM — OCT 30]: Audit sealed by executive order. Do not investigate Subsoil."
        ),
        "lore_0_hint": "VAULT MAP: 24k gold watches stored in the Southwest wing of the Upper Floors.",

        "lore_1_title": "Tape B2: \"Money. Fame. History.\"",
        "lore_1_div": "PROJECT K-PG // OMEGA CLEARANCE",
        "lore_1_meta": "DATE: 2019-11-12 23:41  |  ROOM B2 DESK RECORDER  |  VERBATIM",
        "lore_1_body": (
            "[VACUUM PUMP HUM IN BACKGROUND — FAINT GEIGER COUNTER CLICKS]\n\n"
            "[DR. ELENA VASCONCELOS]: \"Arthur, look at Chamber #02's spectrometry! Heavy irradiation isn't "
            "rebuilding clean dinosaur genomes. The reptilian snake-DNA splices triggered violent teratogenesis. "
            "The specimens emit 4.8 Sieverts/hour, have no eyelids, and lunge at any sound above 40 decibels!\"\n\n"
            "[DR. ARTHUR MENDONÇA — HEAD OF INNOVATION]: \"They breathe. They hunt. The first living prehistoric "
            "bloodline in 66 million years is standing behind that reinforced glass.\"\n\n"
            "[DR. ELENA]: \"Those aren't dinosaurs, Arthur — they're radioactive abominations rotting from the "
            "inside! One lock failure turns this whole complex into a mass grave! Why risk everything for this?!\"\n\n"
            "[4 SECONDS OF SILENCE — SOUND OF A FOLDER CLOSING]\n\n"
            "[DR. ARTHUR MENDONÇA]: \"Money. Fame. History.\"\n"
            "[END OF RECORDING — SCHEDULED FOR PERMANENT PURGE]"
        ),
        "lore_1_hint": "VAULT MAP: Sealed Vacuum Chambers lie behind the 'LABORATÓRIO' door in Subsoil.",

        "lore_2_title": "Black-Box Log: 02:14 AM Collapse",
        "lore_2_div": "SUPERCOMPUTER DIVISION // FAULT LOG",
        "lore_2_meta": "DATE: 2019-11-14 02:14  |  MAINFRAME ZEP-9000  |  AUTOMATED LOG",
        "lore_2_body": (
            "UNINTERRUPTED COLLAPSE SEQUENCE — NIGHT SHIFT\n\n"
            "  02:14:03 — 14.2 Sv gamma spike in Vacuum Chamber #02. Subsoil mag-locks corrupted.\n"
            "  02:14:09 — B2 acoustic sensor logs shattered blast glass and human screams.\n"
            "  02:14:15 — Subsoil draws 340% substation load trying to force blast doors shut.\n"
            "  02:14:19 — Power surge fries Upper Floor mainframes; electrical fire detected.\n"
            "  02:14:22 — Fire suppression floods Upper Floors with 9 TONS of pure CO2 gas.\n"
            "  02:16:04 — [FORENSIC NOTE]: CO2 is invisible, odorless, and 1.53x heavier than air, forming a "
            "silent 1.3m death blanket along the floor. Seven engineers who crouched beneath the smoke suffocated.\n\n"
            "SURVIVAL RULE: NEVER CROUCH IN CO2 LEAKS — STAND UP OR CLIMB ONTO CRATES!"
        ),
        "lore_2_hint": "VAULT MAP: High-value Rare Fossils are locked in the Deep South Pit of Subsoil.",

        "lore_3_title": "North Wing: Snakes & -196°C N2 Rupture",
        "lore_3_div": "CRYOGENICS & VIVARIUM DIVISION",
        "lore_3_meta": "DATE: 2019-11-14 02:18  |  AUTHOR: Eng. Ricardo Teles  |  CUT OFF",
        "lore_3_body": (
            "\"IF MAINTENANCE READS THIS, DO NOT CROSS THE NORTH HALLWAY CARRYING HEAVY GEAR!\"\n\n"
            "When the CO2 sirens tripped, vivarium staff fled — leaving the venomous snake terrariums "
            "(used as reptilian DNA donors for the Subsoil project) unlocked. Snakes swarmed every warm "
            "corner and slithered under the low mist.\n\n"
            "Worse, shockwaves ruptured the main Liquid Nitrogen (-196°C) lines. Thermal shock fractured "
            "the concrete slabs from inside. I watched Jonas take two steps with a toolbox across a frosted "
            "slab — dust fell, steel snapped twice, and the floor vanished straight down to the Ground Floor.\n\n"
            "FIELD NOTE: Extreme N2 cold paralyzes cold-blooded snakes, but cuts floor weight capacity in half. "
            "Drop or throw heavy loot before crossing cracked slabs!"
        ),
        "lore_3_hint": "STRUCTURAL WARNING: Slabs near N2 frost collapse easily above 12–18 kg.",

        "lore_4_title": "Subsoil Trap: \"Cement-Water\"",
        "lore_4_div": "SUBSOIL ENGINEERING // ALERT",
        "lore_4_meta": "DATE: 2019-11-14 02:29  |  AUTHOR: Eng. Ricardo Teles  |  FINAL LOG",
        "lore_4_body": (
            "FAILED CONTAINMENT REPORT — LEVEL -7m\n\n"
            "Corporate sent 80 pallets of Portland cement powder to entomb Mendonça's lab in concrete if "
            "containment failed. We ran out of time. At 02:23 the main grid died and drainage pumps stopped.\n\n"
            "Acidic groundwater, spilled lab reagents, and tons of torn cement powder mixed into a thick, "
            "100% opaque grey sludge. Under a flashlight beam it looks like solid cured concrete — but step "
            "past the shallow rim and it swallows you and your gear whole.\n\n"
            "Constant ceiling leaks are also shorting electrical panels and frying preserved terminals. "
            "The main stair ceiling is already shedding dust — if it caves in, only the NW service stairs remain."
        ),
        "lore_4_hint": "ESCAPE ROUTE: The Northwest Alternate Service Stairs in Subsoil never collapse.",

        "lore_5_title": "Police Directive: \"Chemical Hazard\" Cover",
        "lore_5_div": "PERIMETER CONTAINMENT COMMAND // RESTRICTED",
        "lore_5_meta": "DATE: 2019-11-19  |  TO: Cpl. Marcos Ferreira (Ground Patrol)",
        "lore_5_body": (
            "ORDER #412 — ZEPASA PLANT 04 LOCKDOWN\n\n"
            "Following executive agreement with Zepasa legal counsel, the plant remains sealed indefinitely "
            "under the official designation \"Industrial Chemical Hazard\".\n\n"
            "STRICT PATROL ORDERS:\n"
            "  1. Patrol GROUND FLOOR ONLY. Arrest all trespassers on sight.\n"
            "  2. STRICTLY FORBIDDEN under court-martial to enter Subsoil or condemned Upper Floors.\n"
            "  3. Disregard roars, thumps, or radio interference originating below ground.\n\n"
            "[HANDWRITTEN NOTE BY CPL. FERREIRA ON BACK]:\n"
            "\"Last week a burglar sprinted up the Subsoil stairs screaming. I swear to God I saw two huge "
            "yellow eyes rising behind him in the dark... then the thing slammed to a halt when Ground Floor "
            "air and light hit it, and backed down into the pit. What the hell did Zepasa bury down there?\""
        ),
        "lore_5_hint": "EXTRACTION: The getaway van waits in the South Front Yard (outside Police patrol).",

        "lore_6_title": "Bio-Dossier: K-Pg Specimens",
        "lore_6_div": "PALEOGENETICS LAB B2 // RESTRICTED",
        "lore_6_meta": "DATE: 2019-11-13 19:05  |  AUTHOR: Dr. Elena Vasconcelos  |  FINAL NOTES",
        "lore_6_body": (
            "FIELD NOTES — VACUUM CHAMBERS #01–#03 (DEEP SUBSOIL)\n\n"
            "Logging specimen behavior in case I don't survive tonight's shift:\n\n"
            "• EXTREME PHOTOPHOBIA: Radiation burned away their nictitating membranes. Their eyes glow "
            "yellow-green in total darkness, but Ground Floor light and clean air inflict acute neural pain — "
            "they will never cross the top of the stairs.\n"
            "• ACOUSTIC HUNTERS: Instantly lock onto sludge footsteps, microphone noise, Geiger counter clicks, "
            "and especially the \"PSSSHHH!\" decompression blast of a breached vacuum chamber.\n"
            "• EM INTERFERENCE: Radioactive bone mass disrupts electronics — if your flashlight flickers and "
            "radio static spikes out of nowhere, RUN. One is within 12 meters."
        ),
        "lore_6_hint": "TACTICAL TIP: Turn off the Geiger counter when sneaking, and retreat upstairs to break pursuit.",

        "lore_7_title": "Previous Crew's Note (\"Crow\")",
        "lore_7_div": "ABANDONED RECORDER // LOCKER ROOM",
        "lore_7_meta": "DATE: 11 DAYS AGO  |  AUTHOR: \"Crow\" (Ghost Crew)  |  BLOODSTAINED",
        "lore_7_body": (
            "\"If another crew broke in after us and found this room, read fast before patrol loops back:\n\n"
            "1. The 24k gold watches pay huge, but some have impact anti-theft alarms — drop one and the whole "
            "building hears it.\n"
            "2. Preserved mainframes sell well and hold vault maps, but booting them strains old wiring "
            "(lights flicker and fans roar). Keep them out of ceiling drips.\n"
            "3. We only found ONE Geiger Counter on this table. Lucas left his switched ON downstairs... "
            "the clicking led the big one from the pit straight onto his neck.\n"
            "4. The fossils at the bottom are worth $20k+ each, but crack on hard hits — carry them in pairs.\n\n"
            "I'm making a run for the NW stairs. If our van isn't outside, we weren't the ones who drove it away.\""
        ),
        "lore_7_hint": "GEAR: The table beside you holds the unique Geiger Counter, Tactical Flashlight, and P3 Filters."
    },

    "es": {
        "btn_dossier": "EXPEDIENTE ZEPASA (HISTORIA — %d/%d)",
        "dossier_title": "EXPEDIENTE CONFIDENCIAL — PLANTA 04 ZEPASA",
        "dossier_prologue_hdr": "━━━ INFORME DE LA OPERACIÓN (02:00 AM) ━━━",
        "dossier_prologue_body": (
            "Hace seis años, la Planta 04 de Zepasa fue sellada de la noche a la mañana bajo el rótulo oficial "
            "de \"Riesgo Químico Nivel 4\". Ningún perito independiente pudo entrar jamás.\n\n"
            "Lo que sabe el público: fabricaba relojes de oro 24k, almacenaba toneladas de nitrógeno líquido "
            "y construía supercomputadoras militares.\n"
            "Lo que descubrió el bajo mundo: adentro quedaron bóvedas millonarias, mainframes intactos y algo "
            "enterrado en el Subsuelo que vale una fortuna en el mercado negro.\n\n"
            "La policía solo patrulla la Planta Baja cubierta de maleza; nadie se atreve a subir a los pisos "
            "condenados ni bajar al Subsuelo. Enciende los terminales para descubrir qué ocurrió a las 02:14."
        ),
        "dossier_files_hdr": "\n━━━ ARCHIVOS RECUPERADOS (%d / %d) ━━━",
        "dossier_locked": "🔒 [ARCHIVO BLOQUEADO] %s — Encuentra este terminal en la fábrica",
        "dossier_read_btn": "📄 %s — %s",
        "dossier_close": "CERRAR EXPEDIENTE",

        "lore_0_title": "Auditoría Interna: Las Tres Fachadas",
        "lore_0_div": "CONTROLADORÍA CENTRAL // CONFIDENCIAL",
        "lore_0_meta": "FECHA: 28/10/2019  |  AUTOR: Auditoría #09  |  SECTOR: Administración",
        "lore_0_body": (
            "INFORME DE ANOMALÍA — COMPLEJO ZEPASA PLANTA 04\n\n"
            "La planta genera 1.400 millones/año con tres divisiones legítimas bajo el mismo techo:\n"
            "  1. DIVISIÓN DE RELOJES: cronómetros de oro 24k y microengranajes suizos.\n"
            "  2. DIVISIÓN DE NITRÓGENO: importación y almacenamiento criogénico de N2 líquido (-196°C).\n"
            "  3. SUPERCOMPUTADORAS: salas limpias con supresión automática por gas CO2.\n\n"
            "ANOMALÍA CRÍTICA:\n"
            "En 14 meses desaparecieron 42 toneladas de Nitrógeno Líquido y 18,4 MWh/mes sin facturar. "
            "Los ductos bajan por un foso oculto directo al Subsuelo B2, con acceso exclusivo del Jefe "
            "de Innovación, Dr. Arthur Mendonça.\n\n"
            "[NOTA DE DIRECCIÓN]: Auditoría archivada por orden ejecutiva. Prohibido investigar el Subsuelo."
        ),
        "lore_0_hint": "MAPA DE BÓVEDAS: Relojes de oro 24k guardados en el ala Suroeste superior.",

        "lore_1_title": "Grabación B2: \"Dinero. Fama. Historia.\"",
        "lore_1_div": "PROYECTO K-PG // SECRETO OMEGA",
        "lore_1_meta": "FECHA: 12/11/2019 23:41  |  GRABADORA SALA B2  |  AUDIO ÍNTEGRO",
        "lore_1_body": (
            "[ZUMBIDO DE BOMBAS DE VACÍO — CLICS LEVES DE CONTADOR GEIGER]\n\n"
            "[DRA. ELENA VASCONCELOS]: \"¡Arthur, mira la espectrometría de la Cámara #02! La radiación pesada "
            "y los injertos de ADN de serpiente provocaron una mutación aberrante. ¡Los especímenes emiten "
            "4,8 Sieverts/hora, no tienen párpados y atacan cualquier ruido sobre 40 decibelios!\"\n\n"
            "[DR. ARTHUR MENDONÇA]: \"Respiran. Cazan. La primera estirpe prehistórica viva en 66 millones "
            "de años está tras ese cristal blindado.\"\n\n"
            "[DRA. ELENA]: \"¡No son dinosaurios, son abominaciones radiactivas! Si falla una traba, todo "
            "el complejo será una tumba. ¿Por qué arriesgarlo todo?!\"\n\n"
            "[4 SEGUNDOS DE SILENCIO — CARPETA CERRÁNDOSE]\n\n"
            "[DR. ARTHUR MENDONÇA]: \"Dinero. Fama. Historia.\""
        ),
        "lore_1_hint": "MAPA DE BÓVEDAS: Cámaras de Vacío selladas tras la puerta 'LABORATÓRIO' en Subsuelo.",

        "lore_2_title": "Caja Negra: La Madrugada de las 02:14",
        "lore_2_div": "SUPERCOMPUTADORAS // REGISTRO DE FALLO",
        "lore_2_meta": "FECHA: 14/11/2019 02:14  |  MAINFRAME ZEP-9000  |  AUTOMÁTICO",
        "lore_2_body": (
            "SECUENCIA DE COLAPSO — TURNO NOCTURNO\n\n"
            "  02:14:03 — Pulso gamma de 14,2 Sv en Cámara #02. Trabas magnéticas corrompidas.\n"
            "  02:14:09 — Sensor acústico B2 registra cristales rotos y gritos humanos.\n"
            "  02:14:19 — Sobrecarga eléctrica quema las supercomputadoras superiores.\n"
            "  02:14:22 — Supresión automática libera 9 TONELADAS de gas CO2 puro en pisos altos.\n"
            "  02:16:04 — [NOTA FORENSE]: El CO2 es invisible y 1,53x más denso que el aire; forma un manto "
            "letal de 1,3m al ras del suelo. Siete técnicos que se agacharon se asfixiaron en silencio.\n\n"
            "REGLA: ¡NUNCA TE AGACHES EN FUGAS DE CO2 — PONTE DE PIE O SUBE A CAJAS!"
        ),
        "lore_2_hint": "MAPA DE BÓVEDAS: Fósiles Raros guardados en el Foso Profundo al Sur del Subsuelo.",

        "lore_3_title": "Ala Norte: Serpientes y Fuga de N2 (-196°C)",
        "lore_3_div": "CRIOGENIA Y BIOTERIO",
        "lore_3_meta": "FECHA: 14/11/2019 02:18  |  AUTOR: Ing. Ricardo Teles  |  INTERRUMPIDO",
        "lore_3_body": (
            "\"¡SI ALGUIEN LEE ESTO, NO CRUCE EL PASILLO NORTE CON PESO!\"\n\n"
            "Al sonar la alarma de CO2, el personal huyó dejando abiertos los terrarios de serpientes venenosas "
            "(usadas como donantes de ADN reptiliano). Se ocultaron en rincones secos y bajo la niebla.\n\n"
            "Las vibraciones rompieron ductos de Nitrógeno Líquido (-196°C), agrietando el hormigón por dentro. "
            "Vi a Jonas dar dos pasos sobre una losa congelada: cayó polvo, crujió el metal y el suelo colapsó "
            "hasta Planta Baja. El frío paraliza a las serpientes, pero parte en dos la resistencia del piso."
        ),
        "lore_3_hint": "ALERTA: Las losas cerca del hielo de N2 colapsan fácilmente con más de 12–18 kg.",

        "lore_4_title": "Subsuelo: La Trampa del \"Agua-Cemento\"",
        "lore_4_div": "INGENIERÍA SUBTERRÁNEA // ALERTA",
        "lore_4_meta": "FECHA: 14/11/2019 02:29  |  AUTOR: Ing. Ricardo Teles  |  ÚLTIMA TRANSMISIÓN",
        "lore_4_body": (
            "CONTENCIÓN FALLIDA — NIVEL -7m\n\n"
            "La dirección envió 80 palets de cemento Portland para sepultar el laboratorio si algo salía mal. "
            "A las 02:23 murió la red eléctrica y las bombas de drenaje pararon para siempre.\n\n"
            "Agua ácida, químicos derramados y toneladas de polvo de cemento formaron un lodo gris 100% opaco. "
            "Bajo la linterna parece hormigón sólido, pero si pisas hondo te traga con todo tu equipo. "
            "Las goteras queman los terminales intactos y la escalera principal amenaza derrumbe."
        ),
        "lore_4_hint": "ESCAPE: La Escalera de Servicio Noroeste del Subsuelo nunca colapsa.",

        "lore_5_title": "Directiva Policial: Encubrimiento \"Riesgo Químico\"",
        "lore_5_div": "COMANDO DE PERÍMETRO // RESTRINGIDO",
        "lore_5_meta": "FECHA: 19/11/2019  |  PARA: Cabo Marcos Ferreira (Patrulla Planta Baja)",
        "lore_5_body": (
            "ORDEN Nº 412 — AISLAMIENTO PLANTA 04\n\n"
            "Por acuerdo legal con Zepasa, la fábrica queda sellada oficialmente como \"Riesgo Químico\".\n"
            "  1. Patrullar SOLO Planta Baja. Arresto inmediato a invasores.\n"
            "  2. PROHIBIDO bajar al Subsuelo o subir a los pisos condenados.\n\n"
            "[NOTA A MANO DEL CABO FERREIRA]:\n"
            "\"La semana pasada un intruso salió gritando de la escalera del Subsuelo. Juro que vi dos ojos "
            "amarillos enormes subiendo detrás en la oscuridad... pero la criatura frenó al sentir el aire "
            "limpio y la luz de Planta Baja, y retrocedió al pozo. ¿Qué enterró Zepasa ahí abajo?\""
        ),
        "lore_5_hint": "EXTRACCIÓN: La furgoneta de escape espera en el patio Sur (fuera de patrulla).",

        "lore_6_title": "Informe Biológico: Especímenes K-Pg",
        "lore_6_div": "LABORATORIO B2 // RESTRINGIDO",
        "lore_6_meta": "FECHA: 13/11/2019 19:05  |  AUTOR: Dra. Elena Vasconcelos",
        "lore_6_body": (
            "NOTAS DE CAMPO — CÁMARAS DE VACÍO (SUBSUELO PROFUNDO)\n\n"
            "• FOTOFOBIA EXTREMA: Sus ojos brillan verde-amarillo en la oscuridad total, pero la luz y aire "
            "limpio de Planta Baja les provocan dolor agudo — jamás cruzan la cima de las escaleras.\n"
            "• CAZA ACÚSTICA: Detectan pasos en lodo, voz en el micrófono, clics del Geiger y el estallido "
            "\"PSSSHHH!\" al romper una cámara de vacío.\n"
            "• INTERFERENCIA EM: Si tu linterna parpadea y la radio chisporrotea sin motivo, CORRE. "
            "Uno está a menos de 12 metros."
        ),
        "lore_6_hint": "CONSEJO: Apaga el Geiger al sigilo y sube a Planta Baja para cortar persecuciones.",

        "lore_7_title": "Nota de la Banda Anterior (\"Cuervo\")",
        "lore_7_div": "GRABADORA ABANDONADA // SALA DE EQUIPO",
        "lore_7_meta": "HACE 11 DÍAS  |  AUTOR: \"Cuervo\"  |  MANCHADA DE SANGRE",
        "lore_7_body": (
            "\"Si otra banda entró después de nosotros, lean rápido:\n\n"
            "1. Los relojes de oro 24k tienen micro-alarmas de impacto: si caen al suelo, alertan todo el edificio.\n"
            "2. Los mainframes traen mapas de bóvedas, pero hacen parpadear las luces y rugir los ventiladores.\n"
            "3. Solo hay UN Contador Geiger en esta mesa. Lucas dejó el suyo encendido abajo y el clic guió "
            "al monstruo directo a su cuello.\n"
            "4. Los fósiles del fondo valen más de $20.000, pero se agrietan con golpes: cárguenlos en dúo.\n\n"
            "Voy hacia la escalera Noroeste. Si nuestra furgoneta no está afuera, no fuimos nosotros quienes escaparon.\""
        ),
        "lore_7_hint": "EQUIPO: En la mesa de al lado están el único Geiger, Linterna Táctica y Filtros P3."
    },

    "ru": {
        "btn_dossier": "ДОСЬЕ ZEPASA (ИСТОРИЯ — %d/%d)",
        "dossier_title": "СЕКРЕТНОЕ ДОСЬЕ — ЗАВОД ZEPASA №04",
        "dossier_prologue_hdr": "━━━ БРИФИНГ ОПЕРАЦИИ (02:00) ━━━",
        "dossier_prologue_body": (
            "Шесть лет назад Завод №04 корпорации Zepasa был экстренно опечатан под официальным предлогом "
            "«Химической угрозы 4-го уровня». Ни одного независимого эксперта внутрь не пустили.\n\n"
            "Что знает публика: завод выпускал золотые часы 24k, хранил тонны жидкого азота и собирал "
            "военные суперкомпьютеры.\n"
            "Что узнал преступный мир: внутри остались сейфы с золотом, уцелевшие мейнфреймы и нечто "
            "в Подземелье, стоящее целого состояния на чёрном рынке.\n\n"
            "Полиция патрулирует только заросший 1-й этаж — никто не смеет подняться на аварийные этажи "
            "или спуститься в Подземелье. Включайте терминалы, чтобы узнать правду о ночи 02:14."
        ),
        "dossier_files_hdr": "\n━━━ НАЙДЕННЫЕ ФАЙЛЫ (%d / %d) ━━━",
        "dossier_locked": "🔒 [ЗАБЛОКИРОВАНО] %s — Найдите этот терминал на заводе",
        "dossier_read_btn": "📄 %s — %s",
        "dossier_close": "ЗАКРЫТЬ ДОСЬЕ",

        "lore_0_title": "Внутренний аудит: Три ширмы Zepasa",
        "lore_0_div": "ЦЕНТРАЛЬНЫЙ АУДИТ // СЕКРЕТНО",
        "lore_0_meta": "ДАТА: 28.10.2019  |  АВТОР: Аудит #09  |  СЕКТОР: Администрация",
        "lore_0_body": (
            "ОТЧЁТ О РАСХОЖДЕНИЯХ — ЗАВОД ZEPASA №04\n\n"
            "Три легальных подразделения приносят $1,4 млрд/год под одной крышей:\n"
            "  1. ЧАСОВОЕ: хронометры из золота 24k и швейцарские механизмы.\n"
            "  2. АЗОТНОЕ: криогенное хранение тонн жидкого азота N2 (-196°C).\n"
            "  3. СУПЕРКОМПЬЮТЕРЫ: чистые залы с автоматическим пожаротушением CO2.\n\n"
            "КРИТИЧЕСКАЯ АНОМАЛИЯ:\n"
            "За 14 месяцев бесследно исчезли 42 тонны жидкого азота и 18,4 МВт·ч/мес. Трубы уходят "
            "в неучтённую шахту прямо в Подземелье B2, доступ куда есть только у главы инноваций "
            "доктора Артура Мендонсы.\n\n"
            "[РЕЗОЛЮЦИЯ СОВЕТА]: Аудит закрыт приказом сверху. В Подземелье не спускаться."
        ),
        "lore_0_hint": "КАРТА СЕЙФОВ: Золотые часы 24k — в юго-западном крыле верхних этажей.",

        "lore_1_title": "Запись B2: «Деньги. Слава. История.»",
        "lore_1_div": "ПРОЕКТ K-PG // ДОПУСК ОМЕГА",
        "lore_1_meta": "ДАТА: 12.11.2019 23:41  |  ДИКТОФОН КОМНАТЫ B2  |  СТЕНОГРАММА",
        "lore_1_body": (
            "[ГУЛ ВАКУУМНЫХ НАСОСОВ — РЕДКИЕ ЩЕЛЧКИ СЧЁТЧИКА ГЕЙГЕРА]\n\n"
            "[Д-Р ЕЛЕНА ВАСКОНСЕЛОС]: «Артур, посмотри на спектрометрию Камеры #02! Облучение и вставки "
            "змеиной ДНК вызвали чудовищную мутацию. Особи фонят на 4,8 Зиверт/час, лишены век и бросаются "
            "на любой звук громче 40 децибел!»\n\n"
            "[Д-Р АРТУР МЕНДОНСА]: «Они дышат. Они охотятся. Первая доисторическая линия за 66 миллионов лет "
            "стоит за этим бронестеклом.»\n\n"
            "[Д-Р ЕЛЕНА]: «Это не динозавры, Артур — это радиоактивные чудовища! Одна поломка замка превратит "
            "завод в братскую могилу! Ради чего этот риск?!»\n\n"
            "[4 СЕКУНДЫ ТИШИНЫ — ЗВУК ЗАКРЫВАЕМОЙ ПАПКИ]\n\n"
            "[Д-Р АРТУР МЕНДОНСА]: «Деньги. Слава. История.»"
        ),
        "lore_1_hint": "КАРТА СЕЙФОВ: Вакуумные камеры спрятаны за дверью 'LABORATÓRIO' в Подземелье.",

        "lore_2_title": "Чёрный ящик: Катастрофа в 02:14",
        "lore_2_div": "СУПЕРКОМПЬЮТЕРЫ // ЖУРНАЛ АВАРИИ",
        "lore_2_meta": "ДАТА: 14.11.2019 02:14  |  МЕЙНФРЕЙМ ZEP-9000  |  АВТОЛОГ",
        "lore_2_body": (
            "ХРОНОЛОГИЯ ОБРУШЕНИЯ — НОЧНАЯ СМЕНА\n\n"
            "  02:14:03 — Гамма-импульс 14,2 Зв в Камере #02. Магнитные замки вышли из строя.\n"
            "  02:14:09 — Акустический датчик B2 зафиксировал звон стекла и крики.\n"
            "  02:14:19 — Скачок 340% сжёг суперкомпьютеры верхних этажей; начался пожар.\n"
            "  02:14:22 — Автоматика сбросила 9 ТОНН чистого газа CO2 на верхние этажи.\n"
            "  02:16:04 — [ЭКСПЕРТИЗА]: CO2 невидим и в 1,53 раза тяжелее воздуха, образуя смертельный слой "
            "1,3 м у пола. Семь инженеров, пригнувшихся от дыма, тихо задохнулись.\n\n"
            "ПРАВИЛО: НЕ ПРИСЕДАЙТЕ В ЗОНАХ CO2 — ВСТАНЬТЕ ИЛИ ЗАЛЕЗЬТЕ НА ЯЩИКИ!"
        ),
        "lore_2_hint": "КАРТА СЕЙФОВ: Редкие фоссилы заперты в Глубокой Яме на юге Подземелья.",

        "lore_3_title": "Северное крыло: Змеи и Азот (-196°C)",
        "lore_3_div": "КРИОГЕНИКА И ВИВАРИЙ",
        "lore_3_meta": "ДАТА: 14.11.2019 02:18  |  АВТОР: Инж. Рикардо Телес  |  ОБРЫВ",
        "lore_3_body": (
            "«КТО ПРОЧТЁТ — НЕ ХОДИТЕ ПО СЕВЕРНОМУ КОРИДОРУ С ТЯЖЁЛЫМ ГРУЗОМ!»\n\n"
            "При тревоге CO2 персонал бежал, оставив открытыми террариумы с ядовитыми змеями (донорами ДНК "
            "для подземелья). Рептилии расползлись по тёплым углам и под туманом.\n\n"
            "Ударная волна порвала трубы с жидким азотом (-196°C), и бетон пошёл микротрещинами. Я видел, "
            "как Йонас ступил на обледеневшую плиту — посыпалась пыль, два щелчка стали, и пол рухнул прямо "
            "на 1-й этаж. Холод парализует змей, но вдвое ослабляет плиты!"
        ),
        "lore_3_hint": "ВНИМАНИЕ: Плиты у утечек N2 легко ломаются при весе свыше 12–18 кг.",

        "lore_4_title": "Подземелье: Ловушка «Цемент-воды»",
        "lore_4_div": "ПОДЗЕМНАЯ ИНЖЕНЕРИЯ // ТРЕВОГА",
        "lore_4_meta": "ДАТА: 14.11.2019 02:29  |  АВТОР: Инж. Рикардо Телес  |  ПОСЛЕДНЯЯ ЗАПИСЬ",
        "lore_4_body": (
            "ОТЧЁТ О ПРОВАЛЕ КОНСЕРВАЦИИ — УРОВЕНЬ -7м\n\n"
            "Руководство прислало 80 паллет портландцемента, чтобы залить лабораторию бетоном в случае ЧП. "
            "Мы не успели. В 02:23 свет погас и дренажные насосы встали навсегда.\n\n"
            "Кислая грунтовая вода, реагенты и тонны цементной пыли превратились в густую непрозрачную "
            "серую жижу. В свете фонаря она выглядит как сухой бетон — но шаг глубже, и вас затянет с головой. "
            "Протечки с потолка жгут терминалы, а главная лестница вот-вот рухнет."
        ),
        "lore_4_hint": "ОТХОД: Служебная лестница в северо-западном углу Подземелья никогда не обрушивается.",

        "lore_5_title": "Приказ полиции: Прикрытие «Хим. угроза»",
        "lore_5_div": "КОМАНДОВАНИЕ ПЕРИМЕТРА // ДСП",
        "lore_5_meta": "ДАТА: 19.11.2019  |  КОМУ: Капралу Маркосу Феррейре (Патруль 1-го этажа)",
        "lore_5_body": (
            "ПРИКАЗ №412 — БЛОКИРОВКА ЗАВОДА №04\n\n"
            "По соглашению с юристами Zepasa объект закрыт под официальным грифом «Химическая угроза».\n"
            "  1. Патрулировать ТОЛЬКО 1-й этаж. Задерживать всех проникших.\n"
            "  2. ПОД УГРОЗОЙ ТРИБУНАЛА запрещён спуск в Подземелье и подъём на верхние этажи.\n\n"
            "[ПРИПИСКА КАПРАЛА ФЕРРЕЙРЫ НА ОБОРОТЕ]:\n"
            "«На прошлой неделе вор вылетел с подвальной лестницы с диким криком. Клянусь, за ним из тьмы "
            "поднимались два огромных жёлтых глаза... но тварь резко замерла на свету 1-го этажа и отступила "
            "назад в яму. Что, чёрт возьми, Zepasa там закопала?»"
        ),
        "lore_5_hint": "ЭВАКУАЦИЯ: Фургон ждёт в южном дворе 1-го этажа (вне зоны патруля).",

        "lore_6_title": "Биодосье: Особи K-Pg",
        "lore_6_div": "ЛАБОРАТОРИЯ B2 // ОГРАНИЧЕННЫЙ ДОСТУП",
        "lore_6_meta": "ДАТА: 13.11.2019 19:05  |  АВТОР: Д-р Елена Васконселос",
        "lore_6_body": (
            "ПОЛЕВЫЕ ЗАМЕТКИ — ВАКУУМНЫЕ КАМЕРЫ (ГЛУБОКОЕ ПОДЗЕМЕЛЬЕ)\n\n"
            "• СВЕТОБОЯЗНЬ: Глаза светятся жёлто-зелёным в кромешной тьме, но свет и свежий воздух 1-го этажа "
            "вызывают у них острую боль — выше лестницы они не поднимутся.\n"
            "• АКУСТИЧЕСКАЯ ОХОТА: Мгновенно реагируют на шаги в жиже, голос в микрофоне, щелчки Гейгера "
            "и особенно на взрыв разгерметизации «ПШШШ!» при вскрытии вакуумной камеры.\n"
            "• ЭМ-ПОМЕХИ: Если фонарь начинает мигать, а рация шипит без причины — БЕГИТЕ. Особь ближе 12 метров."
        ),
        "lore_6_hint": "ТАКТИКА: Выключайте Гейгер в скрытности и уходите на 1-й этаж, чтобы сбросить погоню.",

        "lore_7_title": "Записка прошлой банды («Ворон»)",
        "lore_7_div": "БРОШЕННЫЙ ДИКТОФОН // КОМНАТА СНАРЯЖЕНИЯ",
        "lore_7_meta": "11 ДНЕЙ НАЗАД  |  АВТОР: «Ворон»  |  В ПЯТНАХ КРОВИ",
        "lore_7_body": (
            "«Если вы залезли после нас — читайте быстро, пока патруль не вернулся:\n\n"
            "1. Золотые часы 24k стоят кучу денег, но при падении включают сирену на весь завод.\n"
            "2. Уцелевшие ПК дают карты сейфов, но сажают сеть (мигает свет, гудят кулеры).\n"
            "3. На столе всего ОДИН счётчик Гейгера. Лукас забыл выключить его внизу — щелчки привели "
            "тварь из ямы прямо к нему.\n"
            "4. Фоссилы на дне стоят $20k+, но трескаются от ударов — носите вдвоём.\n\n"
            "Бегу к северо-западной лестнице. Если нашего фургона нет снаружи — уехали не мы.»"
        ),
        "lore_7_hint": "СНАРЯЖЕНИЕ: Рядом на столе лежат единственный Гейгер, тактический фонарь и фильтры P3."
    },

    "fr": {
        "btn_dossier": "DOSSIER ZEPASA (HISTOIRE — %d/%d)",
        "dossier_title": "DOSSIER CLASSIFIÉ — USINE ZEPASA 04",
        "dossier_prologue_hdr": "━━━ BRIEFING DE L'OPÉRATION (02:00) ━━━",
        "dossier_prologue_body": (
            "Il y a six ans, l'Usine 04 de Zepasa fut scellée du jour au lendemain sous couvert de "
            "« Risque Chimique Niveau 4 ». Aucun expert indépendant n'a jamais pu entrer.\n\n"
            "Officiellement : montres en or 24k, stockage d'azote liquide et supercalculateurs.\n"
            "Officieusement : des millions dans des coffres abandonnés et quelque chose au Sous-sol "
            "valant une fortune au marché noir.\n\n"
            "La police ne patrouille que le rez-de-chaussée envahi par les herbes. Allumez les terminaux "
            "pour découvrir ce qui s'est vraiment passé à 02h14."
        ),
        "dossier_files_hdr": "\n━━━ ARCHIVES RÉCUPÉRÉES (%d / %d) ━━━",
        "dossier_locked": "🔒 [FICHIER VERROUILLÉ] %s — Trouvez ce terminal dans l'usine",
        "dossier_read_btn": "📄 %s — %s",
        "dossier_close": "FERMER LE DOSSIER",

        "lore_0_title": "Audit Interne : Les Trois Façades",
        "lore_0_div": "DIRECTION AUDIT // CONFIDENTIEL",
        "lore_0_meta": "DATE : 28/10/2019  |  AUTEUR : Audit #09",
        "lore_0_body": (
            "RAPPORT D'ANOMALIE — COMPLEXE ZEPASA USINE 04\n\n"
            "Trois divisions légitimes génèrent 1,4 milliard $/an sous le même toit : Horlogerie Or 24k, "
            "Azote Liquide (-196°C) et Supercalculateurs à extinction CO2.\n\n"
            "ANOMALIE CRITIQUE : 42 tonnes d'azote liquide et 18,4 MWh/mois disparaissent sans facture "
            "vers un puits caché menant au Sous-sol B2, réservé au Dr Arthur Mendonça.\n\n"
            "[NOTE DU CONSEIL] : Audit classé sans suite par ordre exécutif."
        ),
        "lore_0_hint": "CARTE COFFRES : Montres en or 24k dans l'aile Sud-Ouest supérieure.",

        "lore_1_title": "Bande B2 : « Argent. Gloire. Histoire. »",
        "lore_1_div": "PROJET K-PG // SECRET OMÉGA",
        "lore_1_meta": "DATE : 12/11/2019 23:41  |  SALLE B2  |  TRANSCRIPTION",
        "lore_1_body": (
            "[RONRONNEMENT DES POMPES À VIDE — CLICS GEIGER]\n\n"
            "[DR ELENA VASCONCELOS] : « Arthur, l'irradiation et les greffes d'ADN de serpent dans la "
            "Chambre #02 créent des mutants à 4,8 Sieverts/heure ! Ils attaquent tout bruit au-dessus de 40 dB ! »\n\n"
            "[DR ARTHUR MENDONÇA] : « Ils respirent. Ils chassent. La première lignée préhistorique vivante "
            "depuis 66 millions d'années est derrière cette vitre. »\n\n"
            "[DR ELENA] : « Pourquoi risquer tout le complexe pour ces abominations ?! »\n\n"
            "[4 SECONDES DE SILENCE]\n[DR ARTHUR MENDONÇA] : « Argent. Gloire. Histoire. »"
        ),
        "lore_1_hint": "CARTE COFFRES : Chambres à vide derrière la porte 'LABORATÓRIO' au Sous-sol.",

        "lore_2_title": "Boîte Noire : Effondrement de 02h14",
        "lore_2_div": "SUPERCALCULATEURS // JOURNAL DE PANNE",
        "lore_2_meta": "DATE : 14/11/2019 02:14  |  MAINFRAME ZEP-9000",
        "lore_2_body": (
            "SÉQUENCE DU COLLAPSUS — ÉQUIPE DE NUIT\n\n"
            "  02:14:03 — Pic gamma 14,2 Sv en Chambre #02. Verrous magnétiques détruits.\n"
            "  02:14:19 — Surtension grille les supercalculateurs ; incendie électrique.\n"
            "  02:14:22 — 9 TONNES de gaz CO2 pur inondent les étages supérieurs.\n"
            "  02:16:04 — Invisible et 1,53x plus lourd que l'air, le CO2 forme une nappe mortelle de 1,3m "
            "au sol. Sept techniciens accroupis ont asphyxié en silence.\n\n"
            "RÈGLE : NE VOUS ACCROUPISSEZ JAMAIS DANS LE CO2 — RESTEZ DEBOUT OU SUR DES CAISSES !"
        ),
        "lore_2_hint": "CARTE COFFRES : Fossiles Rares dans la Fosse Profonde au Sud du Sous-sol.",

        "lore_3_title": "Aile Nord : Serpents & Rupture N2 (-196°C)",
        "lore_3_div": "CRIOGÉNIE & VIVARIUM",
        "lore_3_meta": "DATE : 14/11/2019 02:18  |  ING. RICARDO TELES",
        "lore_3_body": (
            "Dans la panique du CO2, les terrariums de serpents venimeux (donneurs d'ADN) sont restés ouverts. "
            "Les conduites d'azote liquide (-196°C) ont éclaté, fissurant le béton armé.\n\n"
            "J'ai vu Jonas faire deux pas sur une dalle gelée : poussière, craquements, puis le sol a cédé "
            "jusqu'au RDC. Le froid paralyse les serpents mais divise par deux la solidité des dalles."
        ),
        "lore_3_hint": "ALERTE : Les dalles près du gel N2 cèdent vite au-delà de 12–18 kg.",

        "lore_4_title": "Sous-sol : Le Piège de « l'Eau-Ciment »",
        "lore_4_div": "INGÉNIERIE SOUS-SOL // ALERTE",
        "lore_4_meta": "DATE : 14/11/2019 02:29  |  ING. RICARDO TELES",
        "lore_4_body": (
            "La direction avait livré 80 palettes de ciment Portland pour murer le labo en urgence. "
            "À 02h23 le courant a coupé et les pompes se sont arrêtées.\n\n"
            "Infiltrations acides, produits chimiques et poudre de ciment forment une boue grise 100% opaque. "
            "Elle ressemble à du béton sec mais engloutit tout. L'escalier principal menace de s'écrouler."
        ),
        "lore_4_hint": "FUITE : L'escalier de service Nord-Ouest du Sous-sol ne s'effondre jamais.",

        "lore_5_title": "Directive Police : Couverture « Risque Chimique »",
        "lore_5_div": "COMMANDEMENT PÉRIMÈTRE // RESTREINT",
        "lore_5_meta": "DATE : 19/11/2019  |  CAPORAL MARCOS FERREIRA",
        "lore_5_body": (
            "ORDRE Nº 412 — BOUCLAGE USINE 04\n"
            "Patrouille EXCLUSIVE au RDC. Interdiction formelle de descendre au Sous-sol.\n\n"
            "[NOTE MANUSCRITE DU CAPORAL FERREIRA] :\n"
            "« La semaine dernière un intrus a surgi de l'escalier du Sous-sol en hurlant. J'ai vu deux "
            "énormes yeux jaunes monter derrière lui dans le noir... puis la chose s'est figée devant la "
            "lumière et l'air du RDC et a reculé. Qu'est-ce que Zepasa a enterré là-dessous ? »"
        ),
        "lore_5_hint": "EXTRACTION : Le fourgon attend dans la cour Sud (hors patrouille).",

        "lore_6_title": "Dossier Bio : Spécimens K-Pg",
        "lore_6_div": "LABO PALÉOGÉNÉTIQUE B2",
        "lore_6_meta": "DATE : 13/11/2019 19:05  |  DR ELENA VASCONCELOS",
        "lore_6_body": (
            "• PHOTOPHOBIE EXTRÊME : Yeux brillants dans le noir total, mais la lumière du RDC leur cause "
            "une douleur aiguë — ils ne franchissent jamais le haut des escaliers.\n"
            "• CHASSE ACOUSTIQUE : Attirés par la boue, le micro, le Geiger et le « PSSSHHH! » des chambres à vide.\n"
            "• INTERFÉRENCE ÉM : Si votre lampe clignote et la radio grésille sans raison, COUREZ. Un prédateur est à < 12m."
        ),
        "lore_6_hint": "TACTIQUE : Coupez le Geiger pour rester discret et fuyez vers le RDC.",

        "lore_7_title": "Note de l'Équipe Précédente (« Corbeau »)",
        "lore_7_div": "ENREGISTREUR ABANDONNÉ // SALLE D'ÉQUIPEMENT",
        "lore_7_meta": "IL Y A 11 JOURS  |  « CORBEAU »  |  TACHÉ DE SANG",
        "lore_7_body": (
            "« Si une autre équipe entre ici, lisez vite :\n"
            "1. Les montres en or 24k ont des alarmes de choc si elles tombent.\n"
            "2. Les terminaux révèlent les coffres mais font clignoter les lumières.\n"
            "3. Il n'y a qu'UN seul Geiger sur cette table. Lucas l'a laissé allumé en bas — le clic a guidé la bête.\n"
            "4. Les fossiles du fond valent 20 000$+ mais fissurent vite : portez-les en duo. »"
        ),
        "lore_7_hint": "ÉQUIPEMENT : La table à côté contient l'unique Geiger, Lampe Tactique et Filtres P3."
    },

    "de": {
        "btn_dossier": "ZEPASA-AKTE (STORY — %d/%d)",
        "dossier_title": "GEHEIMAKTE — ZEPASA WERK 04",
        "dossier_prologue_hdr": "━━━ EINSATZBRIEFING (02:00 UHR) ━━━",
        "dossier_prologue_body": (
            "Vor sechs Jahren wurde Zepasa Werk 04 über Nacht wegen „Chemiegefahr Stufe 4“ versiegelt. "
            "Kein unabhängiger Prüfer durfte jemals hinein.\n\n"
            "Offiziell: 24k-Golduhren, Flüssigstickstoff und Supercomputer.\n"
            "Unterwelt-Gerücht: Millionen in Tresoren und etwas im Untergrund, das auf dem Schwarzmarkt ein Vermögen bringt.\n\n"
            "Die Polizei patrouilliert nur das überwucherte Erdgeschoss. Starte die Terminals, um zu erfahren, "
            "was um 02:14 Uhr wirklich geschah."
        ),
        "dossier_files_hdr": "\n━━━ GEBORGENE AKTEN (%d / %d) ━━━",
        "dossier_locked": "🔒 [GESPERRT] %s — Finde dieses Terminal in der Fabrik",
        "dossier_read_btn": "📄 %s — %s",
        "dossier_close": "AKTE SCHLIESSEN",

        "lore_0_title": "Interne Prüfung: Die drei Fassaden",
        "lore_0_div": "ZENTRALPRÜFUNG // VERTRAULICH",
        "lore_0_meta": "DATUM: 28.10.2019  |  PRÜFER #09",
        "lore_0_body": (
            "ABWEICHUNGSBERICHT — WERK 04\n\n"
            "Drei Sparten erwirtschaften 1,4 Mrd. $/Jahr: 24k-Uhren, Flüssigstickstoff (-196°C) und "
            "CO2-geschützte Supercomputer.\n\n"
            "KRITISCHE ANOMALIE: 42 Tonnen Flüssig-N2 und 18,4 MWh/Monat verschwanden unverbucht durch "
            "einen geheimen Schacht in den Untergrund B2 — Zugang nur für Innovationschef Dr. Arthur Mendonça.\n\n"
            "[VORSTANDSVERMERK]: Prüfung per Vorstandsbeschluss eingestellt."
        ),
        "lore_0_hint": "TRESOR-KARTE: 24k-Golduhren im Südwestflügel der Obergeschosse.",

        "lore_1_title": "Band B2: „Geld. Ruhm. Geschichte.“",
        "lore_1_div": "PROJEKT K-PG // OMEGA-STUFE",
        "lore_1_meta": "DATUM: 12.11.2019 23:41  |  RAUM B2  |  TONBAND",
        "lore_1_body": (
            "[VAKUUMPUMPEN — LEISES GEIGER-KLICKEN]\n\n"
            "[DR. ELENA VASCONCELOS]: „Arthur, die Strahlung und Schlangen-DNA-Splices in Kammer #02 "
            "erzeugen Mutanten mit 4,8 Sievert/Stunde! Sie greifen jedes Geräusch über 40 dB an!“\n\n"
            "[DR. ARTHUR MENDONÇA]: „Sie atmen. Sie jagen. Die erste prähistorische Linie seit 66 Millionen Jahren.“\n\n"
            "[DR. ELENA]: „Warum den ganzen Komplex für diese Abscheulichkeiten riskieren?!“\n\n"
            "[4 SEKUNDEN STILLE]\n[DR. ARTHUR MENDONÇA]: „Geld. Ruhm. Geschichte.“"
        ),
        "lore_1_hint": "TRESOR-KARTE: Vakuumkammern hinter der Tür 'LABORATÓRIO' im Untergrund.",

        "lore_2_title": "Blackbox: Kollaps um 02:14 Uhr",
        "lore_2_div": "SUPERCOMPUTER // FEHLERLOG",
        "lore_2_meta": "DATUM: 14.11.2019 02:14  |  MAINFRAME ZEP-9000",
        "lore_2_body": (
            "KOLLAPS-PROTOKOLL — NACHTSCHICHT\n\n"
            "  02:14:03 — 14,2-Sv-Gammapuls in Kammer #02 sprengt Magnetschlösser.\n"
            "  02:14:19 — Überspannung grillt Supercomputer; Elektrobrand.\n"
            "  02:14:22 — 9 TONNEN reines CO2 fluten die Obergeschosse.\n"
            "  02:16:04 — Unsichtbar und 1,53x schwerer als Luft bildet CO2 eine 1,3m-Todeszone am Boden. "
            "Sieben geduckte Techniker erstickten lautlos.\n\n"
            "REGEL: IN CO2-LECKS NIE DUCKEN — STEHEN BLEIBEN ODER AUF KISTEN STEIGEN!"
        ),
        "lore_2_hint": "TRESOR-KARTE: Seltene Fossilien in der Tiefen Grube im Süden des Untergrunds.",

        "lore_3_title": "Nordflügel: Schlangen & -196°C N2-Bruch",
        "lore_3_div": "KRYOTECHNIK & VIVARIUM",
        "lore_3_meta": "DATUM: 14.11.2019 02:18  |  ING. RICARDO TELES",
        "lore_3_body": (
            "In der Panik blieben die Giftschlangen-Terrarien (DNA-Spender) offen. Gleichzeitig barsten "
            "N2-Rohre (-196°C) und machten den Beton spröde.\n\n"
            "Jonas machte zwei Schritte auf einer vereisten Platte — Staub, zwei Metallknalle, und er stürzte "
            "ins Erdgeschoss. Kälte lähmt Schlangen, halbiert aber die Tragkraft des Bodens."
        ),
        "lore_3_hint": "WARNUNG: Vereiste Platten brechen schnell bei über 12–18 kg Gewicht.",

        "lore_4_title": "Untergrund: Die „Zementwasser“-Falle",
        "lore_4_div": "UNTERGRUND-TECHNIK // ALARM",
        "lore_4_meta": "DATUM: 14.11.2019 02:29  |  ING. RICARDO TELES",
        "lore_4_body": (
            "Der Vorstand schickte 80 Paletten Portlandzement, um das Labor im Notfall einzubetonieren. "
            "Um 02:23 fiel der Strom aus und die Pumpen starben.\n\n"
            "Sickerwasser, Chemikalien und Zementstaub bildeten grauen, 100% blickdichten Schlamm. "
            "Er sieht aus wie fester Beton, verschluckt aber jeden, der tief hineintritt."
        ),
        "lore_4_hint": "FLUCHTWEG: Die Nordwest-Diensttreppe im Untergrund stürzt niemals ein.",

        "lore_5_title": "Polizeibefehl: Tarnung „Chemiegefahr“",
        "lore_5_div": "PERIMETER-KOMMANDO // VERSCHLUSS",
        "lore_5_meta": "DATUM: 19.11.2019  |  KPL. MARCOS FERREIRA",
        "lore_5_body": (
            "BEFEHL #412 — SPERRUNG WERK 04\n"
            "Streife NUR im Erdgeschoss. Untergrund und Obergeschosse streng verboten.\n\n"
            "[NOTIZ VON FERREIRA]: „Letzte Woche rannte ein Einbrecher schreiend die Keller-Treppe hoch. "
            "Hinter ihm stiegen zwei riesige gelbe Augen aus dem Dunkeln — doch im Licht des Erdgeschosses "
            "wich das Ding zurück. Was hat Zepasa dort unten vergraben?“"
        ),
        "lore_5_hint": "FLUCHT: Der Transporter wartet im Südhof (außerhalb der Polizeistreife).",

        "lore_6_title": "Bio-Akte: K-Pg-Exemplare",
        "lore_6_div": "PALÄOGENETIK LABOR B2",
        "lore_6_meta": "DATUM: 13.11.2019 19:05  |  DR. ELENA VASCONCELOS",
        "lore_6_body": (
            "• EXTREME LICHTSCHEU: Gelb-grün glühende Augen im Dunkeln, aber Erdgeschoss-Licht verursacht "
            "starke Schmerzen — sie betreten niemals die oberste Treppenstufe.\n"
            "• AKUSTIK-JÄGER: Reagieren auf Schlamm, Mikrofon, Geiger-Klicks und „PSSSHHH!“ der Vakuumkammern.\n"
            "• EM-STÖRUNG: Flackert deine Lampe und rauscht der Funk plötzlich — LAUF. Es ist unter 12m entfernt."
        ),
        "lore_6_hint": "TIPP: Schalte den Geiger zum Schleichen aus und fliehe ins Erdgeschoss.",

        "lore_7_title": "Notiz der vorigen Crew („Krähe“)",
        "lore_7_div": "ZURÜCKGELASSENES GERÄT // AUSRÜSTUNGSRAUM",
        "lore_7_meta": "VOR 11 TAGEN  |  „KRÄHE“  |  BLUTVERSCHMIERT",
        "lore_7_body": (
            "„Falls eine andere Crew nach uns einsteigt — lest schnell:\n"
            "1. 24k-Golduhren haben Stoßalarme, wenn sie fallen.\n"
            "2. Terminals zeigen Tresore, lassen aber Lichter flackern.\n"
            "3. Es gibt nur EINEN Geigerzähler auf dem Tisch. Lucas ließ ihn unten an — das Klicken verriet ihn.\n"
            "4. Fossilien unten bringen 20.000$+, reißen aber leicht — tragt sie zu zweit.“"
        ),
        "lore_7_hint": "AUSRÜSTUNG: Auf dem Tisch liegen der einzige Geigerzähler, Taschenlampe und P3-Filter."
    },

    "it": {
        "btn_dossier": "DOSSIER ZEPASA (STORIA — %d/%d)",
        "dossier_title": "DOSSIER RISERVATO — IMPIANTO ZEPASA 04",
        "dossier_prologue_hdr": "━━━ BRIEFING OPERAZIONE (02:00) ━━━",
        "dossier_prologue_body": (
            "Sei anni fa l'Impianto 04 di Zepasa fu sigillato all'improvviso per \"Rischio Chimico Livello 4\". "
            "Nessun ispettore indipendente è mai entrato.\n\n"
            "Versione ufficiale: orologi in oro 24k, azoto liquido e supercomputer.\n"
            "Voce del sottobosco: milioni nei caveau e qualcosa nel Sottosuolo che vale una fortuna.\n\n"
            "La polizia pattuglia solo il Piano Terra invaso dall'erba. Accendi i terminali per scoprire "
            "cos'è successo davvero alle 02:14 di quella notte."
        ),
        "dossier_files_hdr": "\n━━━ ARCHIVI RECUPERATI (%d / %d) ━━━",
        "dossier_locked": "🔒 [FILE BLOCCATO] %s — Trova questo terminale in fabbrica",
        "dossier_read_btn": "📄 %s — %s",
        "dossier_close": "CHIUDI DOSSIER",

        "lore_0_title": "Audit Interno: Le Tre Facciate",
        "lore_0_div": "CONTROLLO CENTRALE // RISERVATO",
        "lore_0_meta": "DATA: 28/10/2019  |  AUDIT #09",
        "lore_0_body": (
            "RAPPORTO ANOMALIE — IMPIANTO 04\n\n"
            "Tre divisioni legittime generano 1,4 mld $/anno: Orologi 24k, Azoto Liquido (-196°C) "
            "e Supercomputer protetti da CO2.\n\n"
            "ANOMALIA: 42 tonnellate di N2 liquido e 18,4 MWh/mese spariscono verso il Sottosuolo B2, "
            "accesso esclusivo del Capo Innovazione Dr. Arthur Mendonça.\n\n"
            "[NOTA DIREZIONE]: Audit archiviato per ordine esecutivo."
        ),
        "lore_0_hint": "MAPPA CAVEAU: Orologi 24k nell'ala Sud-Ovest superiore.",

        "lore_1_title": "Nastro B2: «Soldi. Fama. Storia.»",
        "lore_1_div": "PROGETTO K-PG // SEGRETO OMEGA",
        "lore_1_meta": "DATA: 12/11/2019 23:41  |  SALA B2",
        "lore_1_body": (
            "[RONZIO POMPE A VUOTO — CLIC GEIGER]\n\n"
            "[DR.SSA ELENA VASCONCELOS]: «Arthur, le radiazioni e il DNA di serpente nella Camera #02 hanno "
            "creato mutanti da 4,8 Sievert/ora che attaccano ogni rumore sopra i 40 dB!»\n\n"
            "[DR. ARTHUR MENDONÇA]: «Respirano. Cacciano. La prima stirpe preistorica da 66 milioni di anni.»\n\n"
            "[DR.SSA ELENA]: «Perché rischiare l'intero complesso per questi orrori?!»\n\n"
            "[4 SECONDI DI SILENZIO]\n[DR. ARTHUR MENDONÇA]: «Soldi. Fama. Storia.»"
        ),
        "lore_1_hint": "MAPPA CAVEAU: Camere a Vuoto dietro la porta 'LABORATÓRIO' nel Sottosuolo.",

        "lore_2_title": "Scatola Nera: Collasso delle 02:14",
        "lore_2_div": "SUPERCOMPUTER // LOG GUASTI",
        "lore_2_meta": "DATA: 14/11/2019 02:14  |  MAINFRAME ZEP-9000",
        "lore_2_body": (
            "CRONOLOGIA DEL COLLASSO — TURNO NOTTURNO\n\n"
            "  02:14:03 — Impulso gamma 14,2 Sv rompe i blocchi della Camera #02.\n"
            "  02:14:19 — Sovraccarico brucia i supercomputer superiori.\n"
            "  02:14:22 — 9 TONNELLATE di gas CO2 puro inondano i piani alti.\n"
            "  02:16:04 — Invisibile e 1,53x più pesante dell'aria, il CO2 forma uno strato mortale di 1,3m "
            "a terra. Sette tecnici accovacciati sono soffocati in silenzio.\n\n"
            "REGOLA: MAI ACCOVACCIARSI NELLE FUGHE DI CO2 — RESTA IN PIEDI O SALI SULLE CASSE!"
        ),
        "lore_2_hint": "MAPPA CAVEAU: Fossili Rari nella Fossa Profonda a Sud del Sottosuolo.",

        "lore_3_title": "Ala Nord: Serpenti e Rottura N2 (-196°C)",
        "lore_3_div": "CRIOGENIA E VIVARIO",
        "lore_3_meta": "DATA: 14/11/2019 02:18  |  ING. RICARDO TELES",
        "lore_3_body": (
            "Nel panico del CO2 i terrari dei serpenti velenosi (donatori di DNA) rimasero aperti. "
            "I tubi di N2 liquido (-196°C) esplosero, crepando il cemento.\n\n"
            "Ho visto Jonas fare due passi su una lastra gelata: polvere, due schiocchi e il pavimento "
            "è crollato fino al Piano Terra. Il gelo paralizza i serpenti ma dimezza la tenuta del pavimento."
        ),
        "lore_3_hint": "ALLERTA: Le lastre vicino al gelo N2 cedono facilmente oltre 12–18 kg.",

        "lore_4_title": "Sottosuolo: La Trappola «Acqua-Cemento»",
        "lore_4_div": "INGEGNERIA SOTTOSUOLO // ALLERTA",
        "lore_4_meta": "DATA: 14/11/2019 02:29  |  ING. RICARDO TELES",
        "lore_4_body": (
            "La direzione inviò 80 pallet di cemento Portland per sigillare il laboratorio in emergenza. "
            "Alle 02:23 saltò la corrente e le pompe si fermarono.\n\n"
            "Acqua acida, reagenti e polvere di cemento formarono una melma grigia 100% opaca. "
            "Sembra cemento solido ma inghiotte chiunque si spinga oltre i bordi."
        ),
        "lore_4_hint": "FUGA: La Scala di Servizio Nord-Ovest del Sottosuolo non crolla mai.",

        "lore_5_title": "Direttiva Polizia: Copertura «Rischio Chimico»",
        "lore_5_div": "COMANDO PERIMETRO // RISERVATO",
        "lore_5_meta": "DATA: 19/11/2019  |  CAP. MARCOS FERREIRA",
        "lore_5_body": (
            "ORDINE Nº 412 — ISOLAMENTO IMPIANTO 04\n"
            "Pattuglia SOLO al Piano Terra. Divieto assoluto di scendere nel Sottosuolo.\n\n"
            "[NOTA DI FERREIRA]: «Settimana scorsa un intruso è uscito urlando dalle scale del Sottosuolo. "
            "Ho visto due enormi occhi gialli salire dietro di lui nel buio... ma alla luce del Piano Terra "
            "la cosa si è bloccata ed è arretrata. Cosa ha sepolto Zepasa laggiù?»"
        ),
        "lore_5_hint": "ESTRAZIONE: Il furgone attende nel cortile Sud (fuori dalla pattuglia).",

        "lore_6_title": "Referto Bio: Esemplari K-Pg",
        "lore_6_div": "LABORATORIO B2",
        "lore_6_meta": "DATA: 13/11/2019 19:05  |  DR.SSA ELENA VASCONCELOS",
        "lore_6_body": (
            "• FOTOFOBIA ESTREMA: Occhi giallo-verdi nel buio, ma la luce del PT causa dolore acuto — "
            "non oltrepassano mai la cima delle scale.\n"
            "• CACCIA ACUSTICA: Attirati da fango, microfono, Geiger e dal «PSSSHHH!» delle camere a vuoto.\n"
            "• INTERFERENZA EM: Se la torcia sfarfalla e la radio frigge, CORRI. Uno è a meno di 12 metri."
        ),
        "lore_6_hint": "TATTICA: Spegni il Geiger per restare invisibile e sali al Piano Terra.",

        "lore_7_title": "Nota della Banda Precedente («Corvo»)",
        "lore_7_div": "REGISTRATORE ABBANDONATO // SALA ATTREZZI",
        "lore_7_meta": "11 GIORNI FA  |  «CORVO»  |  MACCHIATA DI SANGUE",
        "lore_7_body": (
            "«Se un'altra banda entra dopo di noi, leggete in fretta:\n"
            "1. Gli orologi 24k hanno allarmi d'urto se cadono.\n"
            "2. I terminali mostrano i caveau ma fanno lampeggiare le luci.\n"
            "3. C'è un SOLO Geiger su questo tavolo. Lucas lo ha lasciato acceso giù — il clic lo ha condannato.\n"
            "4. I fossili laggiù valgono 20.000$+ ma si crepano facilmente: portateli in coppia.»"
        ),
        "lore_7_hint": "ATTREZZATURA: Sul tavolo trovi l'unico Geiger, Torcia Tattica e Filtri P3."
    },

    "ja": {
        "btn_dossier": "ZEPASA機密資料 (ストーリー — %d/%d)",
        "dossier_title": "極秘ファイル — ZEPASA 第04工場",
        "dossier_prologue_hdr": "━━━ 作戦ブリーフィング (午前02:00) ━━━",
        "dossier_prologue_body": (
            "6年前、巨大企業Zepasaの第04工場は「レベル4化学危険」の名目で一夜にして封鎖された。"
            "独立調査団の立ち入りは一度も許されていない。\n\n"
            "表向きは24k金時計・液体窒素・スーパーコンピュータ工場。\n"
            "裏社会の噂では、放置された金庫と、地下に眠る闇市場で莫大な値がつく「何か」がある。\n\n"
            "警察は草に覆われた1階だけを巡回し、誰も上層階や地下へ入ろうとしない。"
            "端末を起動し、あの午前2時14分に何が起きたのか暴け。"
        ),
        "dossier_files_hdr": "\n━━━ 回収済みアーカイブ (%d / %d) ━━━",
        "dossier_locked": "🔒 [未回収] %s — 工場内の端末で解読せよ",
        "dossier_read_btn": "📄 %s — %s",
        "dossier_close": "資料を閉じる",

        "lore_0_title": "内部監査：Zepasaの三つの表の顔",
        "lore_0_div": "中央監査部 // 極秘",
        "lore_0_meta": "日付: 2019/10/28  |  監査班 #09",
        "lore_0_body": (
            "不整合報告書 — 第04工場\n\n"
            "3つの正規部門（24k金時計、液体窒素-196°C、CO2消火スパコン）で年商14億ドルを計上。\n\n"
            "重大異常：過去14ヶ月で液体窒素42トンと月間18.4MWhが帳簿外で消失。"
            "配管は図面にない縦坑から地下B2へ直結し、権限は革新部長アーサー・メンドンサ博士のみ。\n\n"
            "【役員追記】役員命令により本監査を凍結。地下への立ち入りを禁ず。"
        ),
        "lore_0_hint": "金庫マップ：24k金時計は上層階・南西ウィングに保管。",

        "lore_1_title": "B2音声：「金。名声。歴史。」",
        "lore_1_div": "K-PG計画 // オメガ機密",
        "lore_1_meta": "日付: 2019/11/12 23:41  |  会議室B2録音",
        "lore_1_body": (
            "【真空ポンプの唸り — 微かなガイガー音】\n\n"
            "【エレナ・ヴァスコンセロス博士】「アーサー、チャンバー#02を見て！高線量照射と毒蛇DNAの"
            "接合で異常変異が起きている。体表4.8シーベルト/時、瞼もなく40dB以上の音に狂暴反応する！」\n\n"
            "【アーサー・メンドンサ博士】「呼吸し、狩りをする。6600万年ぶりの先史血統が目の前にいる。」\n\n"
            "【エレナ博士】「恐竜じゃない、放射能の化け物よ！なぜ施設全体を危険に晒すの？！」\n\n"
            "【4秒の沈黙 — ファイルを閉じる音】\n【メンドンサ博士】「金。名声。歴史。」"
        ),
        "lore_1_hint": "金庫マップ：地下「LABORATÓRIO」扉の奥に真空チャンバー。",

        "lore_2_title": "ブラックボックス：午前02:14崩壊",
        "lore_2_div": "スパコン部門 // 障害ログ",
        "lore_2_meta": "日付: 2019/11/14 02:14  |  MAINFRAME ZEP-9000",
        "lore_2_body": (
            "崩壊シーケンス — 深夜シフト\n\n"
            "  02:14:03 — チャンバー#02で14.2Svガンマ波。地下磁気ロック破損。\n"
            "  02:14:19 — 過負荷340%で上層スパコン焼損・電気火災。\n"
            "  02:14:22 — 自動消火設備が純CO2ガス9トンを上層階へ放出。\n"
            "  02:16:04 — 無色無臭で空気の1.53倍重いCO2が床1.3mに滞留。煙を避けてしゃがんだ7名が静かに窒息。\n\n"
            "生存原則：CO2漏れ区域で絶対にしゃがむな — 立つか箱に登れ！"
        ),
        "lore_2_hint": "金庫マップ：希少化石は地下南端の深淵ピットに封印。",

        "lore_3_title": "北ウィング：毒蛇と液体窒素(-196°C)破裂",
        "lore_3_div": "低温管理・動物実験室",
        "lore_3_meta": "日付: 2019/11/14 02:18  |  技師リカルド・テレス",
        "lore_3_body": (
            "CO2警報のパニックで、DNA提供用の毒蛇ケージが開いたまま放置された。"
            "さらに液体窒素管(-196°C)が破裂し、コンクリート床が内部から脆化。\n\n"
            "凍った床を歩いた同僚の足元から埃と金属音が2回鳴り、そのまま1階へ転落した。"
            "極寒は蛇を麻痺させるが、床の耐荷重を半分に落とす。"
        ),
        "lore_3_hint": "警告：液体窒素付近の床は12〜18kg超で容易に崩落する。",

        "lore_4_title": "地下の罠：「セメント水」の正体",
        "lore_4_div": "地下保全 // 緊急警報",
        "lore_4_meta": "日付: 2019/11/14 02:29  |  技師リカルド・テレス",
        "lore_4_body": (
            "万一に備え研究室を埋めるためセメント粉80パレットが搬入されていたが、02:23に停電し排水ポンプが停止。\n\n"
            "酸性地下水・漏出薬品・セメント粉が混ざり、完全に不透明な灰色の泥沼になった。"
            "ライトでは固い床に見えるが、踏み込めば装備ごと沈む。主階段の天井も崩落寸前だ。"
        ),
        "lore_4_hint": "脱出路：地下北西の予備階段は決して崩落しない。",

        "lore_5_title": "警察指令：「化学危険」隠蔽工作",
        "lore_5_div": "外周封鎖司令部 // 制限文書",
        "lore_5_meta": "日付: 2019/11/19  |  マルコス・フェレイラ伍長",
        "lore_5_body": (
            "指令第412号 — 第04工場封鎖\n"
            "1階のみ巡回。地下および上層階への進入は厳禁。\n\n"
            "【フェレイラ伍長の手書きメモ】\n"
            "「先週、侵入者が地下階段から叫びながら飛び出した。背後の闇に巨大な黄色い二つの目が"
            "見えたんだ…だが1階の風と光を浴びた瞬間、あれは急停止して地下へ戻っていった。何を埋めたんだ？」"
        ),
        "lore_5_hint": "脱出：逃走用バンは1階南の前庭（警察巡回エリア外）で待機。",

        "lore_6_title": "生物所見：K-PG個体",
        "lore_6_div": "古遺伝学研究室 B2",
        "lore_6_meta": "日付: 2019/11/13 19:05  |  エレナ・ヴァスコンセロス博士",
        "lore_6_body": (
            "・極度の光恐怖症：暗闇で黄緑に光る目を持つが、1階の自然光と外気で激痛を起こし階段を上らない。\n"
            "・聴覚狩猟：泥の音・マイク音声・ガイガー音・真空チャンバーの「プシュッ！」に即反応。\n"
            "・電磁干渉：ライトが点滅し無線にノイズが走ったら逃げろ。12m以内にいる。"
        ),
        "lore_6_hint": "戦術：潜伏中はガイガーを切り、追われたら1階階段へ逃げ込め。",

        "lore_7_title": "先客のメモ（「クロウ」）",
        "lore_7_div": "放置録音機 // 装備室",
        "lore_7_meta": "11日前  |  「クロウ」  |  血痕付着",
        "lore_7_body": (
            "「俺たちの後に潜入した連中へ、急いで読め：\n"
            "1. 24k金時計は落とすと衝撃アラームが鳴り響く。\n"
            "2. 端末には金庫マップがあるが、起動すると照明が点滅しファンが唸る。\n"
            "3. ガイガーはこの机に1台だけ。ルーカスは地下で点けっぱなしにして音でやられた。\n"
            "4. 地下の化石は$20k以上だが割れやすい。必ず2人で運べ。」"
        ),
        "lore_7_hint": "装備：隣の机に唯一のガイガー、タクティカルライト、P3フィルターがある。"
    }
}
