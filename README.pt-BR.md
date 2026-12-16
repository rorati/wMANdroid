<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/logo-transparent-white.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/brand/logo-transparent-black.svg">
    <img alt="wMANdroid" src="docs/brand/logo-transparent-black.svg" width="260">
  </picture>
</p>

<h1 align="center">wMANdroid</h1>

<p align="center">
  Cliente Android nativo em <strong>Material 3 Expressive</strong> para controlar o plugin <a href="https://github.com/aldostools/webMAN-MOD"><strong>webMAN MOD</strong></a> pela rede local.
</p>

<p align="center">
  <a href="README.md">🇺🇸 English</a> &nbsp;|&nbsp; 🇧🇷 <strong>Português</strong>
</p>

<p align="center">
  <img alt="Versão v0.3.0" src="https://img.shields.io/badge/release-v0.3.0-0070D1?style=flat-square">
  <img alt="Android 8.0+ (API 26)" src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square">
  <img alt="Kotlin 2.0.21" src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square">
  <img alt="Material 3 Expressive" src="https://img.shields.io/badge/Material%203-Expressive-6750A4?style=flat-square">
  <img alt="Licença GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square">
</p>

---

## Visão geral

O **wMANdroid** (`com.webman.android`) é um aplicativo Android nativo em **Kotlin + Jetpack Compose** para monitorar e controlar consoles com [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) na rede local via HTTP.

O cliente foi projetado respeitando as limitações do servidor HTTP embarcado no console (`MAX_WWW_THREADS = 8`):

- Limite rígido de concorrência no cliente (`maxRequests = 4`, `maxRequestsPerHost = 2`) e encerramento explícito de socket em comandos.
- Ativação de modo Admin sob demanda somente após resposta de bloqueio administrativo, evitando esgotar as tentativas de senha.
- Carregamento sob demanda nas abas secundárias para manter a abertura e a tela inicial responsivas.
- Cache em disco de `100 MB` para capas via Coil, reduzindo tráfego repetido na rede local.

---

## Principais recursos

- **Navegação e ciclo de vida**
  - Deslize horizontal interativo entre as 5 abas principais (`Início`, `Biblioteca`, `Funções`, `Arquivos`, `webMAN`), sincronizado com a barra inferior e o rail, preservando rolagem, gestos internos e preferência de movimento reduzido.
  - Fechamento automático após 3 minutos contínuos sem conexão em primeiro plano, exibindo confirmação se houver transferência de arquivos ou operação de pacotes ativa.
- **Início**
  - Telemetria em tempo real de CPU e GPU (`RSX`) com indicação visual de temperatura e cabeçalho responsivo para telas estreitas ou fontes ampliadas.
  - Controle da ventoinha nos modos `SYSCON`, `Dinâmico`, `Manual` e `Modo Clássico`.
  - Exibição do conteúdo montado com opção de desmontar, além do atalho **Voltar ao último jogo**.
  - Bloco **Jogos e aplicativos** exibindo diretamente os títulos instalados no XMB junto à pasta **Meus Jogos** (acesso ao catálogo da Biblioteca sem duplicações).
  - Ações rápidas personalizáveis e botões opcionais de energia (reiniciar / desligar) na barra superior.
- **Biblioteca**
  - Consulta limpa ao console na abertura e na troca de perfil, sem persistir lista/metadados offline (mantendo em disco apenas o cache de capas de 100 MB).
  - Títulos do XMB exibidos diretamente junto à pasta **Meus Jogos** para os jogos do [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD), com busca e filtros unificados alcançando o conteúdo da pasta.
  - Busca por título ou Title ID, alternância entre grade e lista e filtros por categoria (`Todos`, `Console`, `Clássico 2`, `Clássico 1`, `Portátil`, `Vídeos`, `ROMs`).
  - Ficha do jogo com montagem, montar e iniciar, desmontagem, opções avançadas e botão **Atualizar jogo** (explicação prévia, limpeza da capa em cache e reescaneamento do catálogo no console).
- **Funções**
  - Controle virtual (**VPAD**) com **Capturar tela** do XMB em `.bmp` na pasta escolhida pelo usuário via SAF, controle de exibição e ações rápidas de sistema.
  - Painel **PS3MAPI** (LEDs, buzzer, mapeamento de pastas, módulos/plugins, syscalls, Artemis e `IDPS`/`PSID` protegidos por biometria/bloqueio do aparelho com `FLAG_SECURE` e ocultação automática).
  - Ajuste de clock gráfico (**Overclock RSX**), **Gráfico térmico**, **Catálogo de atualizações** com checagem sequencial de disponibilidade, ações de plugin (**Descarregar** com confirmação padrão e **Desinstalar** com contagem regressiva de 5s na edição Full) e **Ajuda do webMAN MOD** abrindo a página do console no navegador quando disponível.
- **Gerenciador de Pacotes**
  - Organização direta em 4 ações: **Conteúdo da rede**, **Instalar arquivos de pacote**, **Excluir arquivos de pacote** e **Baixar arquivo por URL no console**.
  - Fluxo verificado para instalação e exclusão de arquivos `.pkg`, diferenciando estados reais (`Em andamento`, `Concluído`, `Não foi possível confirmar` e `Falhou`) sem falsos erros.
- **Gerenciador de Arquivos e Transferências**
  - Navegação de diretórios no console, editor de texto integrado e fila de transferências.
- **Configurações do aplicativo e do [webMAN MOD](https://github.com/aldostools/webMAN-MOD)**
  - Gerenciamento de múltiplos perfis de console na rede local e proteção biométrica para senhas, endereços `MAC` e identificadores sensíveis.
  - Tema claro/escuro/sistema, suporte a Cores Dinâmicas (Android 12+) e seletor de idioma integrado (**Seguir idioma do celular**, **Português (Brasil)** e **English (United States)**).
  - Controle de exibição dos botões de energia na barra superior do Início.
  - Notificação de status com ícone compacto dedicado, ícone expandido da marca, ações dinâmicas quando online (**Desligar**, **Reiniciar** com confirmação no app e **Inserir disco** / **Ejetar disco**) e **Alerta de superaquecimento no Android** (desligado por padrão).
  - Nova seção **Atualizações do aplicativo** integrada ao GitHub Releases (`rorati/wmandroid`) com verificação automática opcional, notas da versão, download cancelável com progresso e instalação via `FileProvider`.
  - Formulário completo de configurações do [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) organizado em 10 seções com busca, filtros horizontais, validação de salvamento e confirmações para ações sensíveis.

---

## Requisitos

- **Android 8.0 (API 26)** ou superior.
- Console conectado à **mesma rede local (Wi-Fi/LAN)** com o plugin [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) ativo e acessível via HTTP (testado com [webMAN MOD](https://github.com/aldostools/webMAN-MOD) `1.47.50`).

---

## Download e instalação

Baixe o pacote pronto na página de lançamentos:

👉 **[GitHub Releases — rorati/wmandroid](https://github.com/rorati/wmandroid/releases)**

- Arquivo da versão atual: **`wMANdroid-v0.3.0.apk`**. Você também pode verificar, baixar e instalar novas versões diretamente em **Configurações do app → Atualizações do aplicativo**.
- Por ser distribuído fora de loja oficial, autorize a instalação de fontes desconhecidas no Android quando solicitado.
- Os APKs publicados no GitHub Releases são builds de release (sem depuração) assinados com a chave própria de release. Builds debug são apenas para uso local em desenvolvimento. Se você estiver migrando de uma versão debug anterior (`v0.2.0` ou `v0.1.0`), desinstale-a antes de instalar esta release.

---

## Compilação e testes

### Pré-requisitos de build

- **JDK 17** ou **JDK 21** (target bytecode `17`)
- **Android SDK 35** (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, `buildToolsVersion = "35.0.0"`)

### Comandos

Execute dentro do diretório do projeto Android:

```bash
# Rodar todos os testes unitários (100 testes)
./gradlew testDebugUnitTest

# Compilar o APK Debug
./gradlew assembleDebug

# Instalar no aparelho conectado via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

O APK compilado é gerado em `app/build/outputs/apk/debug/app-debug.apk`.

---

## Arquitetura e stack técnica

- **Linguagem e UI:** Kotlin `2.0.21`, Jetpack Compose (BOM `2024.12.01`), Material 3 Expressive (`1.5.0-alpha18`) com `MaterialExpressiveTheme` e `MotionScheme.expressive()`.
- **Navegação e ciclo de vida:** `navigation-compose` `2.8.5`, `lifecycle` `2.8.7`.
- **Rede, HTML e imagens:** `OkHttp` `4.12.0`, `Jsoup` `1.18.3`, `Coil` `2.7.0`.
- **Persistência e serialização:** `DataStore Preferences` `1.1.1`, `kotlinx-serialization-json` `1.7.3`, `kotlinx-coroutines` `1.9.0`.
- **Segurança e biometria:** `androidx.biometric` `1.1.0` para autenticação por biometria/bloqueio do aparelho e proteção de tela `FLAG_SECURE`.
- **Injeção de dependências:** manual via `AppContainer`, mantendo tempo de inicialização reduzido e ausência de geradores KSP.
- **Qualidade e testes:** suíte de **100 testes unitários** com `JUnit 4` e `MockWebServer`, cobrindo parsers binários/HTML, codificação de URL, compatibilidade de regex com ICU no Android, ações de notificação, verificação de atualizações no GitHub, repositório e comportamento de ViewModels.
- **Referência do protocolo:** consulte [docs/WEBMAN_PROTOCOL.md](docs/WEBMAN_PROTOCOL.md) para o mapa completo de rotas e serviços suportados.

---

## Identidade visual (`docs/brand/`)

Os ativos vetoriais monocromáticos oficiais ficam em `docs/brand/` (do kit **wMANdroid Material 3**):

| Arquivo | Uso |
|---|---|
| `logo-transparent-white.svg` / `logo-transparent-black.svg` | Marca completa sem fundo (temas escuro e claro) |
| `logo-dark.svg` / `logo-light.svg` | Marca completa com fundo sólido `#000000` / `#FFFFFF` |
| `symbol-dark.svg` / `symbol-light.svg` | Símbolo vetorial sem tipografia |
| `adaptive-foreground.svg` / `adaptive-background.svg` / `adaptive-monochrome.svg` | Camadas `108×108` para ícone adaptativo no Android (`API 26+` e `API 33+`) |

> Nota: a identidade visual foi adaptada para uso em interfaces Material 3 e não é um ícone oficial do Google.

---

## Permissões

| Permissão | Finalidade |
|---|---|
| `INTERNET` | Comunicação HTTP na rede local com o servidor do [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) |
| `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Verificar conectividade de rede local antes e durante as requisições |
| `POST_NOTIFICATIONS` | Exibir notificação persistente opcional e alertas térmicos no Android 13+ |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Manter monitoramento contínuo opcional de status e temperatura em segundo plano |
| `REQUEST_INSTALL_PACKAGES` | Abrir o instalador do sistema após verificar atualização opcional pelo GitHub Releases |

---

## Créditos

- [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) — mantido por [**aldostools**](https://github.com/aldostools) e colaboradores da comunidade. Todos os serviços locais HTTP, FTP e `PS3MAPI` controlados pelo **wMANdroid** são fornecidos por esse plugin.
- **webMAN** — plugin original criado por **DeanK**.
- Documentação oficial de comandos e protocolo: [Wiki oficial do **webMAN MOD**](https://github.com/aldostools/webMAN-MOD/wiki).

---

## Licença e aviso

Distribuído sob a licença **[GNU General Public License v3.0](LICENSE)**.

O **wMANdroid** é um projeto independente voltado ao controle do [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) em rede local e não possui afiliação, patrocínio ou endosso de fabricantes de hardware ou plataformas proprietárias.
