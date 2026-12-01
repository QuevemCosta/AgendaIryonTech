# Agenda IryonTech

Aplicativo Android **offline-first** para gestão cotidiana de clientes, agendamentos, atendimentos e backups criptografados, desenvolvido em **Kotlin** e **Jetpack Compose**.

---

## Motivação e Propósito do Projeto

A ideia central do **Agenda IryonTech** nasceu de uma necessidade prática do dia a dia: **não encontrar na loja de aplicativos uma solução enxuta, objetiva e sem dependências de nuvem** que reunisse exatamente as opções desejadas para organizar atendimentos técnicos, controlar horários sem conflito, registrar conclusões com valor opcional e manter backups locais seguros.

Além disso, este projeto foi conduzido como um **experimento prático de desenvolvimento utilizando exclusivamente recursos gratuitos** (camada gratuita de IA, ferramentas open-source, JDK portátil, Android SDK Command-Line Tools e VS Code), com o objetivo de testar até onde é possível extrair qualidade arquitetural, segurança e acabamento visual em um ambiente enxuto e sem custos de infraestrutura.

---

## Operação Offline-First e Visão de Evolução

* **Uso cotidiano sem internet:** todo o fluxo principal (clientes, agenda, pesquisa avançada, notificações via `AlarmManager`, histórico e backup criptografado) funciona **100% localmente** no aparelho, sem necessidade de servidor ou conexão.
* **Pronto para evoluir para Multiusuário e Multicolaboração:** a separação clara entre regras de domínio, repositórios e fontes de dados permite que, em versões futuras, seja acoplada uma camada de sincronização remota (API/WebSocket/CRDT ou backend dedicado) para suportar **múltiplos usuários, equipes e colaboração em tempo real**, preservando o núcleo offline-first.

---

## Arquitetura

O aplicativo segue **MVVM + Repository** organizado em camadas desacopladas:

```text
app/src/main/java/com/iryontech/agenda/
├── presentation/   # Telas Jetpack Compose, ViewModels, navegação adaptativa e tema Material 3
├── domain/         # Modelos de domínio, regras de negócio (BusinessRules) e utilitários
├── data/           # Banco SQLite (Room), DAOs, entidades, repositórios e DataStore
├── platform/       # Integrações nativas Android (AlarmManager, BroadcastReceivers, Contatos)
├── backup/         # Exportação, importação, rotação de cópias, Keystore e criptografia AES-256-GCM
└── di/             # Módulos Hilt para injeção de dependência
```

### Stack Tecnológica

| Componente | Tecnologia |
|---|---|
| Linguagem | Kotlin |
| Interface | Jetpack Compose (Material 3, adaptável retrato/paisagem) |
| Injeção de Dependência | Hilt |
| Banco Local | SQLite com Room |
| Preferências | Jetpack DataStore |
| Assincronismo | Kotlin Coroutines & Flow |
| Notificações | `AlarmManager` + `BroadcastReceiver` (`BOOT_COMPLETED`) |
| Tarefas em Segundo Plano | WorkManager (`HiltWorker`) |
| Backup & Segurança | SAF + `AES-256-GCM` + `PBKDF2-HMAC-SHA256` + Android Keystore |
| Navegação | Navigation Compose |

---

## Funcionalidades Implementadas

* **Início e Indicadores:** agenda do dia e métricas por período (*Hoje*, *Últimos 7 dias*, *Mês atual*, *Mês anterior* e *Personalizado*), somando apenas atendimentos concluídos e diferenciando campo vazio (`null`) de `R$ 0,00`.
* **Agenda e Calendário:** visualizações em **Dia**, **Semana** e **Mês**, busca rápida e **Pesquisa Avançada** (cliente, título, detalhamento, período, categoria e status).
* **Gestão de Clientes:** cadastro completo, alerta de possível duplicidade por nome/telefone, arquivamento preservando histórico, cadastro rápido durante o agendamento e importação individual via seletor de contatos do Android.
* **Gestão de Compromissos e Regras de Negócio:**
  * Bloqueio automático de horários sobrepostos (permitindo horários adjacentes; cancelados, não realizados e reagendados não bloqueiam agenda).
  * *Snapshot* de endereço no compromisso com atalho direto para abrir no aplicativo de mapas.
  * Fluxos dedicados para **Conclusão** (preservando data/hora original ao editar), **Cancelamento** (com motivo e sem exclusão física) e **Reagendamento** (criando novo compromisso vinculado ao original).
* **Notificações Locais:** lembretes configuráveis (24h, 2h, 30m, 10m), ações rápidas na notificação (*Confirmar*, *Concluir*, *Reagendar*, *Dispensar*) e reprogramação automática após reinicialização do aparelho.
* **Backup e Restauração:** exportação manual via SAF, agendamento diário automático (padrão 22h, mantendo as 3 cópias mais recentes), proteção por senha com `AES-256-GCM` e cópia de segurança automática antes de qualquer restauração.

---

## Telas do Aplicativo

| Início | Agenda | Clientes |
| :---: | :---: | :---: |
| ![Início](docs/screenshots/01_inicio.jpg) | ![Agenda](docs/screenshots/02_agenda.jpg) | ![Clientes](docs/screenshots/03_clientes.jpg) |

| Histórico | Configurações |
| :---: | :---: |
| ![Histórico](docs/screenshots/04_historico.jpg) | ![Configurações](docs/screenshots/05_configuracoes.jpg) |

---

## Como Compilar e Testar

Pré-requisitos: **JDK 17** e **Android SDK (API 35)**.

```powershell
# Rodar testes unitários (regras de negócio, datas, moeda e criptografia)
.\gradlew.bat testDebugUnitTest

# Gerar APK de debug
.\gradlew.bat assembleDebug

# Instalar via ADB em dispositivo com Depuração USB ativa
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
