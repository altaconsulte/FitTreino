package com.example.data

import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.util.normalizedForSearch

/**
 * Exercícios acrescentados à biblioteca padrão. Uma linha por exercício: nome | aparelho | explicação.
 *
 * O ID vem do nome: mudar um nome aqui cria outro exercício para quem já tem o app.
 */
object ExerciseCatalog {

    /** Aumente ao acrescentar exercícios, para que cheguem a quem já tem o app. */
    const val VERSION = 2

    private val byVersion: Map<Int, List<Exercise>> by lazy {
        mapOf(
            1 to listOf(
                MuscleGroup.PEITO to CHEST,
                MuscleGroup.COSTAS to BACK,
                MuscleGroup.PERNAS to LEGS,
                MuscleGroup.OMBROS to SHOULDERS,
                MuscleGroup.BRACOS to ARMS,
                MuscleGroup.ABDOMEN to CORE,
                MuscleGroup.CARDIO to CARDIO,
                MuscleGroup.CALISTENIA to CALISTHENICS,
                MuscleGroup.FUNCIONAL to FUNCTIONAL,
                MuscleGroup.ALONGAMENTO to STRETCHING
            ),
            2 to listOf(
                MuscleGroup.PEITO to CHEST_2,
                MuscleGroup.COSTAS to BACK_2,
                MuscleGroup.PERNAS to LEGS_2,
                MuscleGroup.OMBROS to SHOULDERS_2,
                MuscleGroup.BRACOS to ARMS_2,
                MuscleGroup.ABDOMEN to CORE_2,
                MuscleGroup.CALISTENIA to CALISTHENICS_2,
                MuscleGroup.ALONGAMENTO to STRETCHING_2
            )
        ).mapValues { (_, groups) -> groups.flatMap { (group, lines) -> parse(group, lines) } }
    }

    val exercises: List<Exercise> by lazy { byVersion.values.flatten() }

    /** O que entrou depois da versão [version]; quem nunca recebeu o catálogo usa 0. */
    fun addedAfter(version: Int): List<Exercise> = byVersion.filterKeys { it > version }.values.flatten()

    /** Exercícios da biblioteca têm ID fixo, e é por ele que o desenho é encontrado. */
    fun isLibraryId(id: String): Boolean = id.startsWith("lib-") || id.startsWith("ex-")

    private fun parse(group: MuscleGroup, lines: String): List<Exercise> =
        lines.trimIndent().lines().filter { it.isNotBlank() }.map { line ->
            val (name, machine, notes) = line.split("|").map { it.trim() }
            val slug = name.normalizedForSearch().replace(Regex("[^a-z0-9]+"), "-").trim('-')
            Exercise(id = "lib-$slug", nome = name, grupoMuscular = group, maquina = machine, observacoes = notes)
        }

    private const val CHEST = """
        Supino Reto com Halteres | Banco reto e halteres | Descer os halteres ao lado do peito e subir sem batê-los no topo.
        Supino Inclinado com Barra | Banco inclinado e barra | Descer a barra até a parte alta do peito, com as escápulas apoiadas no banco.
        Supino Declinado com Barra | Banco declinado e barra | Prender bem os pés e descer a barra até a parte baixa do peito.
        Supino Reto no Smith | Smith e banco reto | Barra na linha do meio do peito. Conferir as travas antes de começar.
        Supino Inclinado no Smith | Smith e banco inclinado | Barra na linha da parte alta do peito, descida controlada.
        Supino Máquina Sentado | Máquina de supino vertical | Ajustar o banco para as mãos ficarem na altura do meio do peito.
        Supino Inclinado Articulado | Máquina articulada inclinada | Empurrar sem tirar as costas do encosto nem travar os cotovelos.
        Crucifixo Reto com Halteres | Banco reto e halteres | Cotovelos levemente dobrados; abrir até sentir o peito alongar.
        Crucifixo Inclinado com Halteres | Banco inclinado e halteres | Abrir em arco, com carga moderada, e subir contraindo o peito.
        Voador (Peck Deck) | Voador | Costas apoiadas; fechar os braços e segurar 1 segundo.
        Crossover Polia Alta | Crossover | Puxar de cima para baixo até as mãos se encontrarem à frente do quadril.
        Crossover Polia Baixa | Crossover | Puxar de baixo para cima até a altura do peito, para a parte alta do peitoral.
        Pullover com Halter | Banco reto e halter | Levar o halter atrás da cabeça com os cotovelos levemente dobrados.
        Paralelas na Máquina Assistida | Graviton | Inclinar um pouco o tronco à frente para trabalhar mais o peito.
    """

    private const val BACK = """
        Puxada Frontal Pegada Fechada | Puxador alto com triângulo | Puxar até a parte alta do peito, com os cotovelos junto ao corpo.
        Puxada Frontal Pegada Supinada | Puxador alto | Palmas voltadas para você; puxar a barra até a parte alta do peito.
        Puxada Articulada | Máquina de puxada articulada | Puxar com os cotovelos em direção à cintura e voltar devagar.
        Pulldown com Braços Estendidos | Polia alta com barra ou corda | Braços quase retos; descer até as coxas usando as costas.
        Barra Fixa no Graviton | Graviton | Escolher a ajuda que permita subir até o queixo passar da barra.
        Remada Unilateral com Halter | Banco reto e halter | Apoiar joelho e mão no banco e puxar o halter em direção ao quadril.
        Remada Cavalinho | Cavalinho (barra T) | Tronco inclinado e coluna reta; puxar até a barriga.
        Remada Máquina Sentado | Máquina de remada | Peito apoiado; aproximar as escápulas no fim do movimento.
        Remada Articulada | Máquina articulada de remada | Puxar os cotovelos para trás sem afastar o peito do apoio.
        Remada Baixa Pegada Aberta | Remada baixa com barra reta | Puxar até a barriga com os cotovelos abertos.
        Remada Unilateral na Polia | Polia baixa com puxador | Puxar até o lado do corpo sem girar o tronco.
        Remada Curvada com Halteres | Halteres | Tronco inclinado e coluna reta; puxar os halteres até a cintura.
        Remada no Smith | Smith | Tronco inclinado e coluna reta; puxar a barra até a barriga.
        Levantamento Terra | Barra livre e anilhas | Barra rente às pernas e coluna reta durante todo o movimento. Aprender a técnica com pouca carga.
        Extensão Lombar no Banco Romano | Banco romano | Subir até alinhar o tronco com as pernas, sem jogar para trás.
        Encolhimento com Halteres | Halteres | Elevar os ombros em direção às orelhas, sem girar. Trabalha o trapézio.
        Encolhimento com Barra | Barra livre | Braços retos; subir os ombros, segurar 1 segundo e descer. Trabalha o trapézio.
    """

    private const val LEGS = """
        Agachamento no Smith | Smith | Pés um pouco à frente do corpo e costas retas.
        Agachamento Hack | Máquina hack | Costas e quadril apoiados; descer sem deixar os joelhos caírem para dentro.
        Agachamento Frontal com Barra | Barra livre e suporte | Barra apoiada na frente dos ombros, com o tronco ereto.
        Agachamento Goblet | Halter ou kettlebell | Segurar o peso junto ao peito e descer com o tronco ereto.
        Agachamento Sumô com Halter | Halter | Pés afastados e pontas para fora. Trabalha glúteos e parte interna da coxa.
        Agachamento Búlgaro | Banco e halteres | Pé de trás no banco; descer na vertical com o peso na perna da frente.
        Leg Press Horizontal | Leg press horizontal | Empurrar com o pé inteiro, sem travar os joelhos.
        Leg Press 45° Unilateral | Leg press 45° | Uma perna de cada vez, sem tirar o quadril do encosto.
        Afundo com Halteres | Halteres | Passo à frente; descer até o joelho de trás quase tocar o chão.
        Passada com Halteres | Halteres e espaço livre | Caminhar em passos longos, descendo a cada passo.
        Afundo no Smith | Smith | Um pé à frente; descer na vertical com o tronco ereto.
        Subida no Banco com Halteres | Banco ou caixa e halteres | Apoiar o pé inteiro e subir sem dar impulso com a perna de baixo.
        Cadeira Flexora | Cadeira flexora | Ajustar o encosto para o joelho ficar na linha do eixo da máquina. Posterior da coxa.
        Flexora em Pé | Flexora vertical | Uma perna de cada vez; dobrar o joelho sem mexer o quadril.
        Stiff com Barra | Barra livre | Joelhos levemente dobrados; descer com a coluna reta até sentir o posterior da coxa.
        Stiff com Halteres | Halteres | Halteres rentes às pernas, levando o quadril para trás.
        Levantamento Terra Romeno | Barra livre | Descer a barra rente às pernas até abaixo dos joelhos, com a coluna reta.
        Levantamento Terra Sumô | Barra livre e anilhas | Pés bem afastados, mãos por dentro das pernas e coluna reta.
        Elevação Pélvica com Barra | Banco e barra com protetor | Costas no banco; subir o quadril e contrair os glúteos por 1 segundo.
        Elevação Pélvica na Máquina | Máquina de elevação pélvica | Ajustar o cinto no quadril e subir até alinhar o tronco com as coxas.
        Glúteo na Polia | Polia baixa com caneleira | Levar a perna para trás sem arquear a lombar.
        Glúteo Máquina (Coice) | Máquina de glúteo | Empurrar para trás com o calcanhar, com o abdômen firme.
        Cadeira Abdutora | Cadeira abdutora | Abrir as pernas e voltar devagar. Trabalha a lateral dos glúteos.
        Cadeira Adutora | Cadeira adutora | Fechar as pernas e voltar devagar. Trabalha a parte interna da coxa.
        Abdução de Quadril na Polia | Polia baixa com caneleira | Levar a perna para o lado sem inclinar o tronco.
        Panturrilha em Pé na Máquina | Máquina de panturrilha em pé | Descer bem o calcanhar e subir o máximo possível.
        Panturrilha Sentado | Máquina de panturrilha sentado | Apoiar a ponta dos pés; descer e subir com amplitude total.
        Panturrilha no Leg Press | Leg press | Só a ponta dos pés na plataforma e joelhos quase retos. Manter as travas de segurança.
        Tibial na Polia ou Elástico | Polia baixa ou elástico | Puxar a ponta do pé em direção à canela.
    """

    private const val SHOULDERS = """
        Desenvolvimento com Barra | Barra livre e suporte | Empurrar a barra acima da cabeça com o abdômen firme.
        Desenvolvimento Máquina | Máquina de desenvolvimento | Costas apoiadas; subir sem travar os cotovelos.
        Desenvolvimento no Smith | Smith e banco | Descer a barra à frente do rosto até a altura do queixo.
        Desenvolvimento Arnold | Banco e halteres | Começar com as palmas voltadas para você e girar enquanto sobe.
        Elevação Lateral na Polia | Polia baixa com puxador | Um braço de cada vez, até a altura do ombro.
        Elevação Lateral Máquina | Máquina de elevação lateral | Subir com os cotovelos até a altura do ombro.
        Elevação Frontal com Halteres | Halteres | Subir à frente até a altura dos ombros, sem balançar.
        Elevação Frontal na Polia | Polia baixa com corda ou barra | De costas para a polia, subir até a altura dos ombros.
        Elevação Frontal com Anilha | Anilha | Segurar a anilha pelas laterais e subir até a altura dos olhos.
        Crucifixo Inverso com Halteres | Halteres | Tronco inclinado; abrir os braços aproximando as escápulas.
        Crucifixo Inverso na Máquina | Voador invertido | Peito no apoio; abrir os braços até a linha dos ombros.
        Face Pull | Polia alta com corda | Puxar a corda em direção ao rosto, com os cotovelos altos.
        Remada Alta com Barra | Barra livre ou barra W | Pegada afastada; subir até o peito e parar antes se incomodar o ombro.
        Rotação Externa de Ombro na Polia | Polia média com puxador | Cotovelo junto ao corpo; girar o antebraço para fora com carga leve.
        Rotação Interna de Ombro na Polia | Polia média com puxador | Cotovelo junto ao corpo; girar o antebraço para dentro com carga leve.
    """

    private const val ARMS = """
        Rosca Direta com Barra Reta | Barra reta | Cotovelos parados ao lado do corpo, sem balançar o tronco. Bíceps.
        Rosca Alternada com Halteres | Halteres | Um braço de cada vez, girando a palma para cima na subida. Bíceps.
        Rosca Martelo | Halteres | Palmas voltadas uma para a outra durante todo o movimento. Bíceps e antebraço.
        Rosca Concentrada | Banco e halter | Cotovelo apoiado na parte interna da coxa. Bíceps.
        Rosca Scott com Barra W | Banco Scott e barra W | Braços apoiados; descer devagar, sem esticar de uma vez. Bíceps.
        Rosca Scott Máquina | Máquina Scott | Axilas junto ao apoio e movimento controlado. Bíceps.
        Rosca Inclinada com Halteres | Banco inclinado e halteres | Braços soltos atrás do tronco para alongar mais o bíceps.
        Rosca Direta na Polia | Polia baixa com barra | Cotovelos fixos e tensão durante todo o movimento. Bíceps.
        Rosca Martelo na Polia com Corda | Polia baixa com corda | Subir com os punhos firmes e os cotovelos parados.
        Tríceps Barra no Pulley | Polia alta com barra | Cotovelos junto ao corpo; estender até o fim.
        Tríceps Pulley Pegada Inversa | Polia alta com barra | Palmas para cima, carga moderada e cotovelos parados.
        Tríceps Testa com Barra W | Banco reto e barra W | Descer a barra até perto da testa movendo só os antebraços.
        Tríceps Francês com Halter | Halter e banco | Halter atrás da cabeça; estender com os cotovelos apontados para cima.
        Tríceps Francês na Polia | Polia com corda | De costas para a polia, estender os braços acima da cabeça.
        Tríceps Coice com Halter | Halter e banco | Braço paralelo ao chão; estender o cotovelo para trás.
        Tríceps Máquina | Máquina de tríceps | Costas apoiadas; empurrar até estender os cotovelos.
        Supino Fechado com Barra | Banco reto e barra | Mãos na largura dos ombros e cotovelos junto ao corpo. Tríceps.
        Rosca Inversa com Barra | Barra reta ou W | Palmas para baixo e punhos firmes. Antebraço.
        Rosca de Punho | Barra ou halteres e banco | Antebraços apoiados; subir e descer só os punhos.
        Rosca de Punho Inversa | Barra ou halteres e banco | Palmas para baixo e antebraços apoiados, com carga leve.
    """

    private const val CORE = """
        Abdominal Supra | Colchonete | Tirar só os ombros do chão, soltando o ar na subida.
        Abdominal Infra | Colchonete ou banco | Elevar o quadril do chão sem dar impulso com as pernas.
        Abdominal Oblíquo | Colchonete | Levar o ombro em direção ao joelho oposto.
        Abdominal Bicicleta | Colchonete | Alternar cotovelo e joelho opostos, em ritmo controlado.
        Abdominal na Máquina | Máquina abdominal | Enrolar o tronco usando o abdômen, sem puxar com os braços.
        Abdominal na Polia com Corda | Polia alta com corda | De joelhos, enrolar o tronco em direção ao chão.
        Abdominal Declinado | Banco declinado | Prender os pés; subir enrolando o tronco e descer devagar.
        Elevação de Pernas na Paralela | Cadeira romana | Costas apoiadas; subir os joelhos ou as pernas sem balançar.
        Prancha Lateral | Colchonete | Corpo alinhado, apoiado no antebraço. Contar o tempo de cada lado.
        Rotação de Tronco na Polia | Polia média com puxador | Girar o tronco com os braços à frente e o quadril estável.
        Pallof Press | Polia média ou elástico | Estender os braços à frente sem deixar o cabo girar o tronco.
        Abdominal com Roda | Roda abdominal e colchonete | De joelhos, ir até onde a lombar não afundar.
        Inseto Morto (Dead Bug) | Colchonete | Lombar no chão; estender braço e perna opostos.
        Abdominal Remador | Colchonete | Subir tronco e joelhos ao mesmo tempo, abraçando as pernas.
        Abdominal na Bola | Bola suíça | Lombar apoiada na bola; subir enrolando o tronco.
    """

    private const val CARDIO = """
        Caminhada na Esteira | Esteira | Postura ereta e ritmo em que ainda dá para conversar. Anotar minutos nas repetições.
        Caminhada Inclinada na Esteira | Esteira | Inclinação moderada, sem se pendurar no apoio.
        Tiros na Esteira (HIIT) | Esteira | Alternar corrida forte e caminhada, por exemplo 30 s por 60 s. Aquecer antes.
        Esteira Curva | Esteira curva | O ritmo vem das suas passadas; começar devagar.
        Bicicleta Ergométrica Vertical | Bicicleta vertical | Selim na altura do quadril, para o joelho ficar levemente dobrado embaixo.
        Bicicleta Ergométrica Horizontal | Bicicleta horizontal | Costas apoiadas; opção confortável para a lombar.
        Bicicleta Spinning | Bicicleta de spinning | Ajustar selim e guidão; variar carga e velocidade.
        Air Bike | Bicicleta com resistência a ar | Usa braços e pernas; quanto mais forte o ritmo, maior a resistência.
        Elíptico (Transport) | Elíptico | Pés inteiros nos pedais e tronco ereto; pouco impacto nas articulações.
        Escada (Simulador) | Escada | Pisar com o pé inteiro e não apoiar o peso do corpo nos braços.
        Remo Ergômetro | Remo indoor | Empurrar com as pernas, inclinar o tronco e só então puxar com os braços.
        Esqui Ergômetro | Ski erg | Puxar os cabos para baixo usando tronco e braços.
        Ergômetro de Braço | Bicicleta de braço | Girar com ritmo constante; opção para quem não pode usar as pernas.
        Pular Corda | Corda | Saltos baixos, girando a corda com os punhos.
        Corrida ao Ar Livre | Rua, parque ou pista | Aumentar tempo e distância aos poucos.
        Caminhada ao Ar Livre | Rua, parque ou pista | Passos firmes, por 20 a 60 minutos.
        Ciclismo ao Ar Livre | Bicicleta e capacete | Pedalar em ritmo constante, respeitando a sinalização.
        Natação | Piscina | Trabalha o corpo todo com pouco impacto.
        Hidroginástica | Piscina | Exercícios na água, com pouco impacto nas articulações.
        Polichinelo | Peso corporal | Abrir e fechar braços e pernas com saltos leves.
        Corrida Parada com Joelhos Altos | Peso corporal | Subir os joelhos até a altura do quadril, em ritmo rápido.
        Step | Plataforma de step | Subir e descer alternando as pernas, com o pé inteiro na plataforma.
        Aula de Dança ou Ritmos | Sala de aula | Aula coletiva; anotar os minutos.
    """

    private const val CALISTHENICS = """
        Flexão de Braço | Peso corporal | Corpo alinhado; descer o peito até perto do chão. Peito e tríceps.
        Flexão com Joelhos Apoiados | Colchonete | Versão mais fácil, com o corpo alinhado dos joelhos aos ombros. Peito.
        Flexão Inclinada | Banco ou barra baixa | Mãos no banco; mais fácil que no chão. Peito.
        Flexão Declinada | Banco | Pés no banco; mais difícil, trabalha a parte alta do peito.
        Flexão Diamante | Peso corporal | Mãos juntas sob o peito e cotovelos perto do corpo. Tríceps.
        Flexão Aberta | Peso corporal | Mãos mais afastadas que os ombros. Peito.
        Flexão Arqueiro | Peso corporal | Descer para um lado, com o outro braço esticado. Avançado.
        Flexão Pike | Peso corporal | Quadril alto; descer a cabeça em direção ao chão. Ombros.
        Parada de Mão na Parede | Parede | Braços estendidos e abdômen firme; contar o tempo. Ombros. Avançado.
        Barra Fixa Pegada Pronada | Barra fixa | Palmas para a frente; subir até o queixo passar da barra. Costas.
        Barra Fixa Pegada Supinada | Barra fixa | Palmas voltadas para você. Costas e bíceps.
        Barra Fixa Pegada Neutra | Barra fixa com pegada neutra | Palmas voltadas uma para a outra. Costas e bíceps.
        Barra Fixa Negativa | Barra fixa e banco | Começar em cima e descer o mais devagar possível. Boa para aprender a barra.
        Barra Fixa com Elástico | Barra fixa e elástico | O elástico ajuda na subida; diminuir a ajuda aos poucos. Costas.
        Remada Invertida | Barra baixa ou fita de suspensão | Corpo alinhado sob a barra; puxar o peito até ela. Costas.
        Mergulho nas Paralelas | Barras paralelas | Descer até os cotovelos dobrarem cerca de 90 graus. Tríceps e peito.
        Mergulho no Banco | Banco | Mãos no banco atrás do corpo; descer sem forçar os ombros. Tríceps.
        Muscle-up | Barra fixa ou argolas | Puxar e passar o tronco acima da barra. Avançado.
        Agachamento Livre sem Peso | Peso corporal | Pés na largura dos ombros e peito aberto. Pernas.
        Agachamento com Salto | Peso corporal | Saltar e cair com os joelhos dobrados, sem fazer barulho. Pernas.
        Agachamento Pistola | Peso corporal | Em uma perna só, com a outra estendida à frente. Avançado. Pernas.
        Afundo sem Peso | Peso corporal | Passo à frente ou atrás, com o tronco ereto. Pernas.
        Cadeirinha na Parede | Parede | Costas na parede e joelhos a 90 graus; contar o tempo. Pernas.
        Ponte de Glúteos | Colchonete | Deitado, subir o quadril e contrair os glúteos.
        Ponte de Glúteos Unilateral | Colchonete | Um pé no chão e a outra perna estendida. Glúteos.
        Panturrilha em Pé sem Peso | Degrau | Descer o calcanhar abaixo do degrau e subir. Panturrilha.
        Elevação de Pernas na Barra | Barra fixa | Pendurado, subir as pernas sem balançar. Abdômen.
        Prancha com Toque no Ombro | Peso corporal | Braços estendidos; tocar o ombro oposto sem girar o quadril. Abdômen.
        Canoa Isométrica (Hollow) | Colchonete | Lombar no chão, com braços e pernas elevados; contar o tempo. Abdômen.
        L-Sit | Barras paralelas ou chão | Pernas estendidas à frente, sem tocar o chão; contar o tempo. Avançado. Abdômen.
        Super-Homem | Colchonete | De barriga para baixo, elevar braços e pernas. Lombar e glúteos.
    """

    private const val FUNCTIONAL = """
        Burpee | Peso corporal | Agachar, estender o corpo no chão, voltar e saltar. Manter o ritmo.
        Mountain Climber | Peso corporal | Em prancha, trazer os joelhos ao peito alternadamente.
        Balanço com Kettlebell | Kettlebell | O impulso vem do quadril, não dos braços; coluna reta.
        Levantamento Turco | Kettlebell | Do chão até ficar em pé com o peso acima da cabeça. Começar sem carga.
        Agachamento com Desenvolvimento (Thruster) | Barra ou halteres | Agachar e usar a subida para empurrar o peso acima da cabeça.
        Arremesso de Bola na Parede | Bola medicinal e parede | Agachar e lançar a bola para o alto ao subir.
        Arremesso de Bola no Chão | Bola medicinal | Levar a bola acima da cabeça e lançar com força no chão.
        Salto na Caixa | Caixa de salto | Cair com o pé inteiro na caixa e descer andando.
        Corda Naval | Corda naval | Joelhos dobrados e tronco firme; fazer ondas alternadas ou juntas.
        Caminhada do Fazendeiro | Halteres ou kettlebells | Caminhar com peso nas mãos e postura ereta. Pegada e abdômen.
        Empurrar Trenó | Trenó | Corpo inclinado e passos curtos e fortes.
        Remada na Fita de Suspensão | Fita de suspensão (TRX) | Corpo alinhado; quanto mais inclinado, mais difícil.
        Flexão na Fita de Suspensão | Fita de suspensão (TRX) | Mãos nas alças e abdômen firme para não balançar.
        Agachamento na Fita de Suspensão | Fita de suspensão (TRX) | Usar as alças para equilíbrio e agachar com o peito aberto.
        Caminhada do Urso | Espaço livre | Mãos e pés no chão, joelhos baixos sem encostar.
        Escada de Agilidade | Escada de agilidade | Passos rápidos e leves dentro dos quadrados.
        Deslocamento Lateral com Elástico | Miniband | Joelhos dobrados e passos para o lado, sem relaxar o elástico. Glúteos.
        Arranco com Halter | Halter | Levar o halter do chão até acima da cabeça em um só movimento. Começar com pouca carga.
        Primeiro Tempo com Barra (Clean) | Barra e anilhas | Levar a barra do chão aos ombros. Aprender a técnica com um profissional.
    """

    private const val STRETCHING = """
        Alongamento de Peito na Parede | Parede | Antebraço na parede; girar o tronco para o lado oposto por 20 a 30 segundos.
        Alongamento de Costas na Barra | Barra ou espaldar | Segurar e levar o quadril para trás por 20 a 30 segundos.
        Alongamento de Ombro Cruzado | Peso corporal | Puxar o braço à frente do peito por 20 a 30 segundos de cada lado.
        Alongamento de Tríceps | Peso corporal | Mão atrás da cabeça; puxar o cotovelo de leve, 20 a 30 segundos de cada lado.
        Alongamento de Pescoço | Peso corporal | Inclinar a cabeça para o lado, sem forçar, por 20 segundos.
        Alongamento de Quadríceps | Apoio ou parede | Em pé, puxar o calcanhar em direção ao glúteo por 20 a 30 segundos.
        Alongamento de Posterior da Coxa | Colchonete | Perna estendida; inclinar o tronco com a coluna reta por 20 a 30 segundos.
        Alongamento de Panturrilha | Parede | Perna de trás estendida e calcanhar no chão por 20 a 30 segundos.
        Alongamento de Glúteos | Colchonete | Deitado, cruzar o tornozelo sobre o joelho e puxar a coxa por 20 a 30 segundos.
        Alongamento de Flexor do Quadril | Colchonete | Um joelho no chão; levar o quadril à frente por 20 a 30 segundos.
        Alongamento Borboleta | Colchonete | Sentado, solas dos pés juntas, aproximando os joelhos do chão sem forçar.
        Postura da Criança | Colchonete | Sentar nos calcanhares e estender os braços à frente. Relaxa a lombar.
        Gato e Vaca | Colchonete | Em quatro apoios, arredondar e arquear a coluna devagar.
        Rotação de Coluna Deitado | Colchonete | Deitado, levar os joelhos para um lado mantendo os ombros no chão.
        Mobilidade de Tornozelo | Parede | Levar o joelho em direção à parede sem tirar o calcanhar do chão.
        Mobilidade de Ombro com Bastão | Bastão ou elástico | Passar o bastão de frente para trás com pegada bem aberta, sem dor.
        Liberação com Rolo | Rolo de espuma | Rolar devagar sobre o músculo, evitando articulações e a lombar.
    """

    private const val CHEST_2 = """
        Crucifixo Reto na Máquina | Máquina de crucifixo (peck deck com pegadores) | Segurar os pegadores com os cotovelos levemente dobrados; fechar à frente do peito e voltar devagar.
        Crucifixo Declinado com Halteres | Banco declinado e halteres | Prender os pés; abrir em arco e subir contraindo a parte baixa do peito.
        Crucifixo Reto no Crossover com Banco | Crossover e banco reto | Banco no centro das polias baixas; fechar os braços acima do peito, com tensão o tempo todo.
        Crucifixo Inclinado no Crossover com Banco | Crossover e banco inclinado | Polias baixas; fechar os braços em arco acima da parte alta do peito.
        Supino Declinado com Halteres | Banco declinado e halteres | Prender bem os pés e descer os halteres ao lado da parte baixa do peito.
        Supino Declinado no Smith | Smith e banco declinado | Barra na linha da parte baixa do peito. Conferir as travas antes de começar.
        Crossover na Altura do Peito | Crossover com polias na altura dos ombros | Um passo à frente; fechar os braços na altura do peito e segurar 1 segundo.
    """

    private const val BACK_2 = """
        Puxada Frontal Pegada Neutra | Puxador alto com barra neutra | Palmas voltadas uma para a outra; puxar até a parte alta do peito.
        Puxada Unilateral na Polia | Puxador alto com puxador de uma mão | Um braço de cada vez, levando o cotovelo em direção à cintura.
        Remada Curvada Pegada Supinada | Barra livre | Palmas para a frente, tronco inclinado e coluna reta; puxar até a barriga.
        Remada com Halteres no Banco Inclinado | Banco inclinado e halteres | Peito apoiado no banco; puxar os halteres até a cintura, sem forçar a lombar.
        Pullover na Máquina | Máquina de pullover | Costas apoiadas; levar os braços de cima até a cintura usando as costas.
        Bom Dia com Barra (Good Morning) | Barra livre | Barra nas costas; levar o quadril para trás com a coluna reta. Começar com pouca carga.
        Levantamento Terra Parcial (Rack Pull) | Barra livre e suporte | Barra na altura dos joelhos; subir estendendo o quadril, com a coluna reta.
        Encolhimento no Smith | Smith | Braços retos; subir os ombros, segurar 1 segundo e descer. Trabalha o trapézio.
        Extensão Lombar na Máquina | Máquina de extensão lombar | Empurrar o apoio para trás devagar, sem arquear demais as costas.
    """

    private const val LEGS_2 = """
        Agachamento com Halteres | Halteres | Halteres ao lado do corpo; descer com o peito aberto e os pés inteiros no chão.
        Afundo para Trás com Halteres | Halteres | Passo para trás; descer até o joelho de trás quase tocar o chão. Poupa mais o joelho.
        Stiff Unilateral com Halter | Halter | Apoiado em uma perna, inclinar o tronco com a coluna reta e a outra perna para trás.
        Cadeira Extensora Unilateral | Cadeira extensora | Uma perna de cada vez, para igualar a força dos dois lados.
        Glúteo em Quatro Apoios com Caneleira | Colchonete e caneleira | Elevar a perna para trás com o abdômen firme, sem arquear a lombar.
        Adução de Quadril na Polia | Polia baixa com caneleira | Cruzar a perna à frente do corpo e voltar devagar. Parte interna da coxa.
        Panturrilha em Pé com Halteres | Degrau e halteres | Ponta dos pés no degrau; descer bem o calcanhar e subir o máximo possível.
        Panturrilha em Pé no Smith | Smith e degrau | Barra nas costas e ponta dos pés no degrau; amplitude total.
        Puxada de Quadril na Polia (Pull Through) | Polia baixa com corda | De costas para a polia, corda entre as pernas; estender o quadril contraindo os glúteos.
    """

    private const val SHOULDERS_2 = """
        Desenvolvimento em Pé com Halteres | Halteres | Abdômen e glúteos firmes; empurrar os halteres acima da cabeça sem arquear as costas.
        Desenvolvimento Sentado com Barra | Banco com encosto e barra | Costas apoiadas; descer a barra até a altura do queixo e empurrar para cima.
        Elevação Lateral Sentado com Halteres | Banco e halteres | Sentado para não balançar; subir até a altura dos ombros.
        Crucifixo Inverso na Polia | Crossover com polias na altura dos ombros | Cabos cruzados à frente; abrir os braços até a linha dos ombros.
        Remada Alta na Polia | Polia baixa com barra ou corda | Subir até o peito com os cotovelos à frente das mãos; parar antes se incomodar o ombro.
        Remada Alta com Halteres | Halteres | Subir os halteres rente ao corpo até o peito, guiando com os cotovelos.
    """

    private const val ARMS_2 = """
        Rosca Spider no Banco Inclinado | Banco inclinado e halteres | Peito apoiado no banco e braços soltos; subir sem mover os cotovelos. Bíceps.
        Rosca Bíceps na Polia Alta | Crossover | Braços abertos na altura dos ombros; trazer as mãos em direção à cabeça. Bíceps.
        Rosca Scott com Halter | Banco Scott e halter | Um braço de cada vez, apoiado, descendo devagar. Bíceps.
        Tríceps Testa com Halteres | Banco reto e halteres | Descer os halteres ao lado da cabeça movendo só os antebraços.
        Tríceps Unilateral na Polia | Polia alta com puxador | Um braço de cada vez, com o cotovelo junto ao corpo.
        Tríceps Coice na Polia | Polia baixa ou média | Tronco inclinado e braço paralelo ao chão; estender o cotovelo para trás.
    """

    private const val CORE_2 = """
        Abdominal Canivete (V-Up) | Colchonete | Subir tronco e pernas ao mesmo tempo, levando as mãos em direção aos pés.
        Elevação de Pernas Deitado | Colchonete | Lombar no chão; subir as pernas e descer devagar, sem encostar.
        Flexão Lateral com Halter | Halter | Inclinar o tronco para o lado do halter e voltar, sem girar. Oblíquos.
        Rotação Russa (Russian Twist) | Colchonete e bola ou anilha | Sentado, tronco inclinado para trás; girar de um lado para o outro. Oblíquos.
        Abdominal Tesoura | Colchonete | Alternar as pernas no ar com a lombar apoiada no chão.
        Perdigueiro (Bird Dog) | Colchonete | Em quatro apoios, estender braço e perna opostos sem girar o quadril.
        Lenhador na Polia | Polia alta com puxador | Puxar em diagonal, de cima para baixo, girando o tronco. Oblíquos.
        Prancha com Elevação de Perna | Colchonete | Em prancha, elevar uma perna de cada vez sem girar o quadril.
    """

    private const val CALISTHENICS_2 = """
        Flexora Nórdica | Colchonete e apoio para os pés | De joelhos, pés presos; descer o corpo reto o mais devagar possível. Avançado. Posterior da coxa.
    """

    private const val STRETCHING_2 = """
        Alongamento Cobra | Colchonete | De barriga para baixo, subir o peito apoiando as mãos, sem tirar o quadril do chão. 20 segundos.
        Alongamento de Posterior em Pé | Peso corporal | Descer as mãos em direção aos pés, com os joelhos levemente soltos, por 20 a 30 segundos.
        Alongamento de Bíceps na Parede | Parede | Mão na parede com o braço esticado; girar o tronco para o lado oposto por 20 a 30 segundos.
    """
}
