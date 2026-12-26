package com.zepasa.game;

/**
 * Complete PT-BR lore archive of Megacorporação Zepasa integrated into computers and signs.
 */
public final class LoreDatabase {
    public static final class LoreEntry {
        public final int id;
        public final String code;
        public final String title;
        public final String division;
        public final String body;
        public final String vaultHint;

        public LoreEntry(int id, String code, String title, String division, String body, String vaultHint) {
            this.id = id;
            this.code = code;
            this.title = title;
            this.division = division;
            this.body = body;
            this.vaultHint = vaultHint;
        }
    }

    public static final LoreEntry[] ENTRIES = new LoreEntry[] {
            new LoreEntry(
                    0,
                    "ZEP-DOC-01",
                    "As Três Divisões da Zepasa",
                    "ADMINISTRAÇÃO CENTRAL",
                    "MEMORANDO INTERNO — COMPLEXO INDUSTRIAL ZEPASA\n\n" +
                    "Nossa planta opera três divisões legítimas sob o mesmo teto:\n" +
                    "1. DIVISÃO DE RELÓGIOS: cronômetros de ouro 24k e precisão suíça.\n" +
                    "2. DIVISÃO DE GÁS NITROGÊNIO: importação e estocagem de toneladas de N2 líquido.\n" +
                    "3. DIVISÃO DE SUPERCOMPUTADORES: mainframes protegidos por sistema automático de supressão a gás CO2.\n\n" +
                    "ATENÇÃO: O estoque de nitrogênio está apresentando desvios semanais não faturados enviados ao Subsolo.",
                    "DICA DE COFRE: Cofres da Divisão de Relógios ficam na Ala Sudoeste dos Andares Superiores."
            ),
            new LoreEntry(
                    1,
                    "ZEP-AUD-404",
                    "Transcrição: \"Dinheiro. Fama. História.\"",
                    "PROJETO SECRETO — SUBSOLO",
                    "GRAVAÇÃO DE ÁUDIO RECUPERADA — SALA DE REUNIÕES B2\n\n" +
                    "[DRA. ELENA]: \"Chefe, os níveis de radiação nas câmaras a vácuo estão fora de escala. " +
                    "Esses fósseis não estão gerando dinossauros viáveis — o tecido sofreu mutação agressiva!\"\n\n" +
                    "[CHEFE DE INOVAÇÃO]: \"Continuem os testes. Aumentem a dose e desviem mais nitrogênio líquido " +
                    "para resfriar as amostras.\"\n\n" +
                    "[DRA. ELENA]: \"Por que arriscar o complexo inteiro nisso?!\"\n\n" +
                    "[CHEFE DE INOVAÇÃO]: \"Dinheiro. Fama. História.\"",
                    "DICA DE COFRE: Câmaras a Vácuo seladas atrás da porta 'LABORATÓRIO' no Subsolo."
            ),
            new LoreEntry(
                    2,
                    "ZEP-LOG-09",
                    "Relatório do Colapso — Pico de Energia e CO2",
                    "DIVISÃO DE SUPERCOMPUTADORES",
                    "REGISTRO AUTOMÁTICO DE FALHA — 02:14 AM\n\n" +
                    "- 02:14:03: Pulso de radiação no Subsolo rompeu a contenção da Câmara #02.\n" +
                    "- 02:14:19: Pico de sobrecarga fritou os supercomputadores dos Andares Superiores.\n" +
                    "- 02:14:22: Sistema automático contra incêndio disparou GÁS CO2 em todo o andar alto.\n" +
                    "- 02:15:01: Como o CO2 é mais pesado que o ar, acumula rente ao chão. " +
                    "AVISO: NÃO SE AGACHE NAS ZONAS DE VAZAMENTO — SUBA EM CAIXAS OU FIQUE DE PÉ!",
                    "DICA DE COFRE: Fósseis Raros foram trancados no Fosso Profundo ao Sul do Subsolo."
            ),
            new LoreEntry(
                    3,
                    "ZEP-LOG-12",
                    "Fuga em Pânico — Cobras e Nitrogênio",
                    "DIVISÃO DE GÁS NITROGÊNIO",
                    "COMUNICADO DE EMERGÊNCIA — ALA NORTE\n\n" +
                    "Durante a evacuação apressada, os terrários de cobras usadas nos testes biológicos " +
                    "ficaram destrancados. Os répteis se espalharam pelos cantos secos e sob a névoa.\n\n" +
                    "Além disso, tubulações de nitrogênio líquido estouraram, congelando e enfraquecendo " +
                    "as lajes do andar superior. Nota de campo: o frio extremo do N2 paralisa as cobras, " +
                    "mas torna o piso ao redor muito mais frágil sob peso excessivo.",
                    "DICA DE COFRE: Evite carregar mais de 18 kg ao cruzar lajes rachadas."
            ),
            new LoreEntry(
                    4,
                    "ZEP-LOG-18",
                    "Inundação Química — A \"Água-Cimento\"",
                    "MANUTENÇÃO DO SUBSOLO",
                    "RELATÓRIO DE INFILTRAÇÃO — BOMBAS DESATIVADAS\n\n" +
                    "Sem energia elétrica, as bombas de drenagem pararam. A mistura de infiltração constante, " +
                    "reagentes químicos vazados e toneladas de pó de concreto formou uma lama cinza espessa " +
                    "e opaca no saguão do Subsolo.\n\n" +
                    "À primeira vista parece um bloco de cimento firme — mas quem pisa fundo afunda junto com " +
                    "qualquer equipamento. Procure bolhas lentas e barris meio submersos.",
                    "DICA DE COFRE: Escada de Serviço Alternativa fica no canto Noroeste do Subsolo."
            ),
            new LoreEntry(
                    5,
                    "ZEP-POL-99",
                    "Interdição Policial — \"Risco Químico\"",
                    "DIRETORIA DE SEGURANÇA",
                    "BOLETIM DE ISOLAMENTO EXTERNO\n\n" +
                    "A polícia cercou o térreo da fábrica Zepasa oficialmente sob pretexto de 'Risco Químico'. " +
                    "As patrulhas não descem ao subsolo e não sobem aos andares condenados — ficam apenas no térreo " +
                    "tomado pelo mato alto.\n\n" +
                    "As criaturas radioativas do subsolo fogem da luz solar e do ar limpo do térreo, " +
                    "recuando na escada. Cuidado: correr no mato ou derrubar pisos de cima chama reforços imediatos.",
                    "DICA DE EXTRAÇÃO: A van de fuga aguarda no pátio frontal do Térreo (Saída Sul)."
            )
    };
}
