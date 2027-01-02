#!/usr/bin/env bash
# NEXUS Core tests: only a JDK is needed. No network, no Android, no external model.
set -euo pipefail
cd "$(dirname "$0")/../.."; O=$(mktemp -d); J=app/src/main/java/com/aiuniverse/nexus
javac -encoding UTF-8 -Xlint:all -Werror -d "$O" $J/core/*.java $J/core/academia/*.java $J/core/acao/*.java -sourcepath app/src/main/java:onira-business/robo $J/AgentLogic.java qa/core/com/aiuniverse/nexus/*.java
cp -r app/src/main/resources/. "$O"/
R="java -Dstdout.encoding=UTF-8 -cp $O com.aiuniverse.nexus"
$R.CoreTest
$R.BriefingTest
$R.NewsWheelTest
$R.SistemaTest
$R.GuiaTest
$R.DiaryTest
$R.JuizoTest
$R.VelocidadeTest
$R.ZapTest
$R.ComandosTest
$R.ConversaTest
$R.ManualTest
$R.SegurancaTest
$R.Legacy
$R.AgendaTest
$R.AnexoTest
$R.NuvemTest
$R.ProcedimentoTest
$R.FallbackTest
$R.CriacaoTest
$R.FilmeTest
$R.AssistirTest
$R.AplicativosTest
$R.TabletTest
$R.ProgressoTest
$R.SoBaseSaidasTest
$R.AtualizacaoTest
$R.NovidadesTest
$R.VisaoTest
# The real Sched.java over a pretend Android (qa/core/agenda/fakes).
A=$(mktemp -d); javac -encoding UTF-8 -Xlint:all -Werror -cp "$O" -d "$A" $J/Sched.java $(find qa/core/agenda -name '*.java')
java -Dstdout.encoding=UTF-8 -cp "$A:$O" com.aiuniverse.nexus.SchedTest
# NATIVO PRIMEIRO e SEM INTERNET: o núcleo inteiro, com todas as especialidades na ordem do tablet (qa/core/nativa).
N=$(mktemp -d); javac -encoding UTF-8 -Xlint:all -Werror -d "$N" $J/core/*.java $J/core/academia/*.java $J/core/acao/*.java $J/core/business/*.java $J/core/business/link/*.java $J/core/fin/*.java $J/core/fontes/*.java onira-business/robo/*.java $J/AgentLogic.java qa/core/com/aiuniverse/nexus/*.java qa/core/nativa/com/aiuniverse/nexus/*.java
java -Dstdout.encoding=UTF-8 -cp "$N:app/src/main/resources" com.aiuniverse.nexus.NativaTest
# Números da empresa não vão a modelo, e o sim para mandar um arquivo vale uma vez (Guardião).
java -Dstdout.encoding=UTF-8 -cp "$N:app/src/main/resources" com.aiuniverse.nexus.ReservadoTest
# Aplicativos: entender o pedido, instalar, estudar, usar e lembrar o caminho.
java -Dstdout.encoding=UTF-8 -cp "$N:app/src/main/resources" com.aiuniverse.nexus.AprendeTest
# "Só a minha base": o mesmo núcleo, sem nenhuma IA, pesquisa ou internet.
java -Dstdout.encoding=UTF-8 -cp "$N:app/src/main/resources" com.aiuniverse.nexus.SoBaseTest
for f in qa/core/frases-*.tsv; do $R.Phrases "$f" core -v | tee /dev/stderr | grep -q " 0 tratadas de forma diferente" ; done 2>&1
