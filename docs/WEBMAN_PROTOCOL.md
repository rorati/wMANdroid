# Investigação Completa — webMAN MOD (PS3) e Site Local

Mapeamento feito diretamente a partir do código-fonte local em [webMAN-MOD](../../webMAN-MOD) (versão `1.47.50`).

---

## 1. Visão Geral do Sistema e Portas de Rede

O webMAN MOD roda em segundo plano no PS3 (CFW Cobra/Mamba ou PS3HEN) e expõe **4 serviços de rede** definidos em [main.c](../../webMAN-MOD/main.c#L177-L180):

| Serviço | Porta Padrão | Protocolo | Função |
| :--- | :---: | :---: | :--- |
| **Servidor Web (WWW)** | `80` | HTTP (`GET`) | Site local, comandos `.ps3`, listagem de jogos, arquivos, temperaturas, controle virtual e API JSON do PS3MAPI |
| **Servidor FTP** | `21` | FTP | Envio/download de arquivos, jogos, capas e comandos `SITE` locais |
| **PS3MAPI** | `7887` | TCP / HTTP | Controle avançado do console (LEDs, buzzer, processos, memória, plugins, syscalls) |
| **NETISO (`ps3netsrv`)** | `38008` | TCP | Streaming de ISOs e pastas de jogos pela rede local (suporta até 5 servidores `net0`–`net4`) |

> [!TIP]
> O servidor HTTP aceita **comandos encadeados** separados por `;/` na mesma requisição (ex.: `/refresh.ps3;/sman.ps3`), e também suporta modo **Admin** (proteção por senha com `pwd=` para ações críticas como `/setup.ps3` e `/delete.ps3`).

### Plugins e Módulos Integrados no PS3
- **wm_proxy**: redireciona cliques do menu XMB para comandos web.
- **sLaunch / VSH Menu**: menus overlay direto no XMB do PS3.
- **RAWSECISO**: monta ISOs em HDs/pendrives **NTFS / exFAT / ext2/3/4**.
- **NETISO**: monta jogos direto da rede (`ps3netsrv`).
- **VshFpsCounter**: contador de FPS e telemetria na tela.
- **Artemis**: engine de cheats (`.ncl`).
- **Video REC**: gravação de vídeo in-game.

---

## 2. Páginas do Site Local do webMAN MOD

Os arquivos estáticos do site local ficam em [html/](../../webMAN-MOD/_Projects_/updater/pkgfiles/USRDIR/html) e são combinados com páginas dinâmicas geradas em [www_client.h](../../webMAN-MOD/include/www/www_client.h).

| URL no PS3 | Arquivo / Origem | O que tem na página |
| :--- | :--- | :--- |
| `/` | Dinâmico (`file_manager.h`) | **Gerenciador de Arquivos**: navega por `/dev_hdd0`, `/dev_usb000`, `/dev_bdvd`, `/dev_blind`, `/net0`, permite montar ISO, ver imagens, copiar/colar/deletar |
| `/index.ps3` | Dinâmico (`index.h`) | **Grade de Jogos** (tema webMAN clássico) com filtro por console/dispositivo/nome |
| `/sman.ps3` | [sman.htm](../../webMAN-MOD/_Projects_/updater/pkgfiles/USRDIR/html/sman.htm) | **Interface sMAN** (barra superior com Refresh, Eject, Insert, Restart, Shutdown, mini-monitor CPU/RSX e menu lateral) |
| `/games.ps3` | [mobile.html](../../webMAN-MOD/_Projects_/updater/pkgfiles/USRDIR/html/mobile.html) / `games.html` | **Coverflow** mobile/desktop para escolher jogos pelas capas |
| `/cpursx.ps3` | Dinâmico (`cpursx.h`) | **Monitor do Sistema**: temperaturas CPU/RSX, % do fan, espaço livre no HD, memória, uptime, jogo montado, versão CFW/HEN, IDPS/PSID |
| `/cpursx_ps3` | Dinâmico (`cpursx_tempc.h`) | Widget compacto de temperatura/fan (usado em `<iframe>` no topo do site) |
| `/tempc.html` e `/tempf.html` | `tempc.html`, `tempf.html`, `gauge.min.js` | **Medidores gráficos (gauges)** de CPU, RSX e Fan em °C ou °F |
| `/pad.html` | `pad.html` | **Controle Virtual (VPAD)** para apertar botões do DualShock 3 pelo navegador |
| `/xmb.html` | [xmb.html](../../webMAN-MOD/_Projects_/updater/pkgfiles/USRDIR/html/xmb.html) | **Tela do XMB ao vivo** (atualiza screenshot a cada 1,5s) + controle virtual |
| `/oc.html` | [oc.html](../../webMAN-MOD/_Projects_/updater/pkgfiles/USRDIR/html/oc.html) | **Overclock RSX** (sliders e medidores de GPU Clock e MEM Clock + botões Default / Overclock 30%) |
| `/setup.ps3` | Dinâmico (`setup.h`) | **Configurações gerais**: controle de fan, scan de pastas/USB/NET, combos, idioma, admin/FTP, clock, overclock |
| `/home.ps3mapi` | Dinâmico (`ps3mapi.h`) | **Painel PS3MAPI**: processos, plugins, memória, syscalls, LEDs e buzzer |
| `/combos.html`, `/help.html`, `/links.html` | HTML estáticos | Lista de atalhos do controle, ajuda offline e links para downloads de addons/capas/temas |

---

## 3. Lista Completa de Comandos HTTP do Sistema

Todos os comandos abaixo são processados pelo servidor HTTP em [include/cmd/](../../webMAN-MOD/include/cmd) e podem ser chamados diretamente pelo app Android via `http://<IP_DO_PS3><comando>`.

### A. Jogos, Discos e Biblioteca
- `/index.ps3`, `/sman.ps3`, `/games.ps3` — Listagem de jogos (PS3, PS2, PS1, PSP, Blu-ray, DVD, ROMs/RetroArch, NPDRM).
- `/mount.ps3<caminho>` ou `/mount_ps3<caminho>` — Monta jogo (ISO ou pasta JB) e opcionalmente inicia automaticamente.
- `/mount.ps3?<busca>` — Busca e monta o primeiro jogo correspondente.
- `/mount.ps3/unmount` — Desmonta o jogo atual.
- `/play.ps3` — Inicia o jogo montado (ou executa itens/funções do XMB).
- `/eject.ps3` e `/insert.ps3` — Ejeta ou insere disco virtual/físico.
- `/refresh.ps3` (e `/refresh.ps3?xmb`) — Reescaneia jogos (HDD, USB, NTFS, NET) e atualiza o XML/HTML.
- `/reloadxmb.ps3` — Recarrega o menu XMB.
- `/fixgame.ps3<caminho>` — Corrige `PARAM.SFO` de jogos que pedem firmware mais novo.
- `/bdinfo.ps3` — Informações do disco/drive Blu-ray.

### B. Temperatura, Cooler (Fan) e Overclock
- `/cpursx.ps3` — Retorna status completo de CPU, RSX, Fan, memória, disco e jogo atual.
- `/cpursx_ps3` — Resumo curto de CPU/RSX/Fan.
- **Controle do Fan via `/cpursx.ps3`:**
  - `/cpursx.ps3?fan=0` (SYSCON), `?fan=1` (Dinâmico), `?fan=2` (Auto #2), `?fan=40` (Manual em %, mínimo 20%).
  - `/cpursx.ps3?mode=syscon|manual|dynamic|auto` ou `/cpursx.ps3?mode` (alterna dinâmico/manual).
  - `/cpursx.ps3?max=68` — Define temperatura alvo do modo dinâmico.
  - `/cpursx.ps3?up` e `/cpursx.ps3?dn` — Sobe ou desce a velocidade do cooler.
- `/gpuclock.ps3`, `/memclock.ps3`, `/memclock2.ps3` — Consulta ou altera frequências de GPU e VRAM do RSX (ex.: `/gpuclock.ps3?650|850|850`).
- `/fps.ps3` — Liga/desliga o contador de FPS na tela.
- `/fixclock.ps3` — Acerta data/hora do PS3 pela internet.

### C. Energia, Sistema e Informações do Console
- `/restart.ps3` e `/reboot.ps3` — Reinicia o PS3 (soft/hard).
- `/shutdown.ps3` — Desliga o PS3.
- `/quit.ps3` — Fecha o jogo atual ou descarrega o webMAN MOD.
- `/recovery.ps3` — Reinicia em Modo Recovery.
- `/rebuild.ps3` — Agenda reconstrução do banco de dados do PS3.
- `/setup.ps3` — Lê ou salva configurações do webMAN MOD.
- `/admin.ps3` — Ativa/desativa modo administrador.
- `/netstatus.ps3` — Status da conexão de rede (IP, MAC, Wi-Fi/Cabo, online/offline).
- `/minver.ps3` — Mostra a versão mínima de firmware suportada pelo console.
- `/consoleid.ps3`, `/idps.ps3`, `/psid.ps3` — Consulta/spoof de IDPS e PSID.
- `/unlockhdd.ps3` — Libera até 8% de espaço reservado no HD interno.
- `/err.ps3` — Consulta códigos de erro do PS3.

### D. Controle Virtual, XMB, Notificações e Mídia
- `/pad.ps3?<botões>` — Simula botões do DualShock 3 (ex.: `up`, `down`, `left`, `right`, `cross`, `circle`, `square`, `triangle`, `start`, `select`, `psbtn`, `l1`, `r1`, etc.).
- `/combo.ps3?<atalho>` — Executa combos/atalhos do webMAN MOD.
- `/popup.ps3?<mensagem>` — Mostra notificação popup direto na TV do PS3 (com suporte a ícone e som).
- `/xmb.ps3` e `/browser.ps3` — Comandos do XMB e navegador:
  - `/browser.ps3$screenshot_xmb?show?fast` — Captura screenshot atual do XMB.
  - `/xmb.ps3$exit` — Sai do jogo para o XMB.
  - `/browser.ps3$music` / `/browser.ps3$video` — Inicia player de música/vídeo.
- `/sysbgm.ps3` — Habilita/desabilita música de fundo (BGM) em jogos.
- `/videorec.ps3` — Inicia/para gravação de vídeo.
- `/qr.ps3` — Gera QR Code de URL/texto.

### E. Gerenciador de Arquivos, PKGs e Downloads
- `/<caminho>` (ex.: `/dev_hdd0`, `/dev_usb000`, `/dev_hdd0/packages`) — Lista pastas ou baixa/abre arquivos.
- `/install.ps3<caminho>` — Instala arquivos `.pkg` remotamente.
- `/download.ps3?url=<link>` — Baixa arquivos diretamente para o PS3.
- `/copy.ps3`, `/cpy.ps3`, `/cut.ps3`, `/paste.ps3` — Copiar/mover arquivos ou ripar disco para o HD.
- `/delete.ps3`, `/rename.ps3`, `/move.ps3`, `/swap.ps3`, `/mkdir.ps3`, `/rmdir.ps3` — Operações de arquivos e pastas.
- `/edit.ps3`, `/view.ps3`, `/hexview.ps3`, `/write.ps3`, `/trunc.ps3` — Ver/editar arquivos de texto ou binários (Hex).
- `/dozip.ps3`, `/unzip.ps3` — Compactar/descompactar arquivos.
- `/md5.ps3`, `/stat.ps3`, `/chmod.ps3` — Hash MD5, tamanho de pasta e permissões.
- `/dev_blind` — Monta/desmonta `/dev_flash` em modo escrita.
- `/extgd.ps3` — Alterna external gameDATA no USB.
- `/remap.ps3` / `/unmap.ps3` — Mapeia/desmapeia caminhos virtuais.
- `/unlocksave.ps3` — Desbloqueia saves de outros perfis.

### F. Recursos Avançados (PS3MAPI, Plugins, Cheats e Personalização)
- `/ps3mapi.ps3?<comando>` — **Retorna respostas em JSON** (ideal para o app Android controlar LEDs, buzzer, listar processos, etc.).
- `/buzzer.ps3mapi` — Emite beeps no PS3.
- `/loadprx.ps3`, `/unloadprx.ps3`, `/reloadprx.ps3` — Carrega/descarrega plugins `.sprx`.
- `/artemis.ps3` — Gerencia cheats do Artemis.
- `/syscall.ps3`, `/dump.ps3`, `/peek.lv*`, `/poke.lv*`, `/find.lv*` — Debugger de memória LV1/LV2/processos e syscalls.
- `/klic.ps3`, `/secureid.ps3`, `/ros.ps3`, `/nobd.ps3` — Ferramentas técnicas de CFW.
- `/gameboot.ps3`, `/wallpaper.ps3` — Troca gameboot, wallpaper e recursos visuais do XMB.
- `/chat.ps3`, `/wait.ps3`, `/abort.ps3` — Chat local e controle de scripts/tarefas.

---

## 4. Mapeamento Funcional para o App Android

- **V1 (Implementada):** Conexão multi-console (DataStore + leitura de nome em `xRegistry.sys`), Início (jogo montado, CPU/RSX, Fan SYSCON/Dinâmico/Manual, ações rápidas), Biblioteca (`slist.bin` → `gamelist.js` → `games.html`/`/index.ps3`) e Dispositivo (armazenamento, RAM, sistema, aparência).
- **Fase 2 (Planejada):** Controle Remoto (VPAD) + tela do XMB ao vivo, Overclock RSX, instalador `.pkg`, gerenciador de arquivos/FTP e painel PS3MAPI (LEDs/Buzzer/Plugins).
