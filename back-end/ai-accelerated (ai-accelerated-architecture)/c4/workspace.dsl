workspace "Sol" "Energia solar por assinatura" {

    model {
        assinante = person "Assinante" "Adere, acompanha a economia e paga"
        operador  = person "Operador da cooperativa" "Aprova adesões, cuida do rateio e dos relatórios"

        distribuidora = softwareSystem "Distribuidora" "Aplica créditos e fatura" "Externo"
        inversores    = softwareSystem "Inversores das usinas" "Enviam a geração" "Externo"
        pagamentos    = softwareSystem "Gateway de pagamento" "Boleto e Pix (simulado no MVP)" "Externo"

        sol = softwareSystem "Sol" "Cotas, lista de rateio, economia e cobrança" {
            api = container "API Sol" "Monólito modular (ADR-SOL-01)" "Java 21, Spring Boot, Spring Modulith" {
                adesao      = component "Adesão" "Assinantes, lista de espera e saída" "Módulo"
                rateio      = component "Rateio" "Cotas por vigência e lista de rateio" "Módulo"
                geracao     = component "Geração" "Usinas, leituras diárias e fechamento" "Módulo"
                compensacao = component "Compensação e cobrança" "Relatório, demonstrativos e cobranças" "Módulo"
            }
            tarefas = container "Tarefas agendadas" "Fechamento da geração e virada de ciclo" "Mesmo artefato e processo da API"
            banco   = container "Banco" "Um esquema por módulo e o registro de eventos" "PostgreSQL 16" "Banco"
        }

        assinante  -> adesao "Adere, consulta e pede a saída" "HTTPS"
        assinante  -> compensacao "Consulta o demonstrativo" "HTTPS"
        operador   -> adesao "Aprova adesões" "HTTPS"
        operador   -> rateio "Gera a lista de rateio" "HTTPS"
        operador   -> compensacao "Importa o relatório e aprova as cobranças" "HTTPS"
        operador   -> distribuidora "Envia a lista de rateio e baixa relatórios" "Portal da distribuidora"
        inversores -> geracao "Geração diária" "HTTPS"

        adesao      -> rateio "Pede e encerra cotas" "API do módulo"
        rateio      -> geracao "Consulta a usina" "API do módulo"
        rateio      -> adesao "ListaDeRateioEnviada" "Evento"
        rateio      -> compensacao "ListaDeRateioEnviada" "Evento"
        geracao     -> compensacao "FechamentoMensalDaUsina" "Evento"
        compensacao -> pagamentos "Emite cobranças" "HTTPS"
        pagamentos  -> compensacao "Avisa o pagamento (HMAC)" "HTTPS"

        adesao      -> banco "Lê e grava" "JDBC"
        rateio      -> banco "Lê e grava" "JDBC"
        geracao     -> banco "Lê e grava" "JDBC"
        compensacao -> banco "Lê e grava" "JDBC"
        tarefas     -> banco "Lê e grava" "JDBC"
    }

    views {
        systemContext sol "Contexto" {
            include *
            autolayout lr
        }
        container sol "Conteineres" {
            include *
            autolayout lr
        }
        component api "Modulos" {
            include *
            autolayout lr
        }
        styles {
            element "Person" {
                shape person
                background #1f5f8b
                color #ffffff
            }
            element "Software System" {
                background #e08e0b
                color #ffffff
            }
            element "Container" {
                background #f2b134
                color #222222
            }
            element "Component" {
                background #f9dc9c
                color #222222
            }
            element "Externo" {
                background #8a8a8a
                color #ffffff
            }
            element "Banco" {
                shape cylinder
            }
        }
    }
}
