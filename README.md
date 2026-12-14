# Recomeço Eclipse

Plugin de itens especiais para servidores **Paper** (Minecraft). Cada item tem habilidades próprias, ativadas por clique/SHIFT, e todo o texto, cooldown e valor é configurável no `config.yml`.

## Requisitos

- Paper `26.3` (API `26.3-R0.1-SNAPSHOT`)
- Java 25
- [LibsDisguises](https://www.spigotmc.org/resources/libs-disguises.81/) *(opcional)* — necessário só para a morfagem do Escudo do Impostor e o disfarce do Capacete do Invasor

## Instalação

1. Baixe o `.jar` (aba **Actions** → artefato `RecomecoEclipse`, ou compile você mesmo).
2. Coloque em `plugins/` e reinicie o servidor.
3. Ajuste `plugins/RecomecoEclipse/config.yml` e use `/eclipse reload`.

## Compilar

```bash
mvn package
```

O jar sai em `target/RecomecoEclipse.jar`.

## Comandos e permissões

| Comando | Descrição | Permissão |
|---|---|---|
| `/eclipse gui` | Abre o menu para pegar os itens | `eclipse.gui` (padrão: todos) |
| `/eclipse reload` | Recarrega o `config.yml` | `eclipse.admin` (padrão: op) |
| `/eclipse resetcoracoes <jogador>` | Zera os corações roubados/perdidos | `eclipse.admin` |

## Itens

| Item | Material | Habilidades |
|---|---|---|
| **Escudo do Impostor** | `SHIELD` | Defesa Explosiva (SHIFT + DIR ao defender, sem destruir blocos), Entidade Secreta (SHIFT + ESQ), Destransformar (DIR), Morfagem em jogador |
| **Bússola do Espião** | `COMPASS` | Bomba de Fumaça, Levitação, Menu do Espião, Invisibilidade, Limpar Track |
| **Capacete do Invasor** | `TURTLE_HELMET` | Barreira, Dash Mortal, Disfarce (usado na cabeça) |
| **Bolsa do Ladrão** | `BUNDLE` | Mão de Roubo, Imortalidade, KeepInventory |
| **Machado do Caçador** | `GOLDEN_AXE` | Rugido (SHIFT + DIR), Dardo tranquilizante (ESQ), Cortes Profundos (SHIFT + ESQ) |
| **Espada do Assassino** | `IRON_SWORD` | Chamas (SHIFT + DIR) e Roubo de Vida: ao matar um player, ele perde 1 coração e você ganha 1 |
| **Picareta do Hacker** | `NETHERITE_PICKAXE` | Aprisionamento (SHIFT + DIR), Troca-Troca (DIR), Haste passivo |
| **Chifre do Gado** | `GOAT_HORN` | Visão Sônica (SHIFT + DIR), Rajada Sônica (SHIFT + ESQ), Caçada (DIR) |
| **Tridente do Trovão** | `TRIDENT` | Invocação de Raios ao arremessar, golpear ou ativar (SHIFT + DIR) |

Os itens são identificados por uma tag interna, então renomear ou trocar a lore no `config.yml` não quebra itens já entregues.

## Adicionando um item novo

1. Em `config.yml`: crie a seção do item (`nome`, `lore`, valores) e uma entrada em `gui.itens`.
2. Em `RecomecoEclipse.java`: crie um `SpecialItem` e registre com `registrarItem("id", item::create)`.
3. Crie um `Listener` com as habilidades (use `item.is(stack)` para identificar o item) e registre-o no `onEnable`.

## Estrutura

```
src/main/java/com/recomeco/eclipse/
  RecomecoEclipse.java   # onEnable, registro de itens
  SpecialItem.java       # item genérico (nome/lore do config + tag interna)
  EclipseCommand.java    # /eclipse
  EclipseGui.java        # menu de itens
  *Listener.java         # habilidades de cada item
src/main/resources/
  plugin.yml
  config.yml
```
