// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

contract ContratoVAIJUNTO {

    // Erro genérico para validações do contrato. O código identifica qual requisito não foi atendido.
    error RequisitoNaoAtendido(uint8 codigo);
    
    // =====================================================
    // ENUMS ANTIGOS - NÃO REORDENAR
    // =====================================================

    enum EstadoCorrida {
        PUBLICADA,
        EM_ANDAMENTO,
        CONCLUIDA,
        CANCELADA
    }

    enum TipoEvento {
        CORRIDA_PUBLICADA,
        RESERVA_SOLICITADA,
        RESERVA_CONFIRMADA,
        RESERVA_CANCELADA,
        RESERVA_RECUSADA,
        CORRIDA_INICIADA,
        CORRIDA_CANCELADA,
        CORRIDA_CONCLUIDA,
        PAGAMENTO_INICIADO,
        PAGAMENTO_CONFIRMADO,
        PAGAMENTO_REEMBOLSADO,
        PAGAMENTO_FALHOU,
        AVALIACAO_REGISTRADA,
        AVALIACAO_CONTESTADA,
        AVALIACAO_REMOVIDA,
        DENUNCIA_REGISTRADA,
        DENUNCIA_ANALISADA,
        DENUNCIA_ACEITA,
        DENUNCIA_REJEITADA,
        OCORRENCIA_REGISTRADA,
        OCORRENCIA_CONFIRMADA,
        OCORRENCIA_REJEITADA
    }

    enum EstadoTrechoFinanceiro {
        COMPROMETIDO,
        PAGO,
        REEMBOLSADO
    }

    // =====================================================
    // ESTRUTURAS DE DADOS
    // =====================================================

    struct Corrida {
        string idGlobal;
        string idMotorista;
        string origem;
        string destino;
        uint256 horarioPartida;
        uint256 quantidadeAssentos;
        uint256 preco;
        EstadoCorrida estado;
        uint256 horarioCriacao;
        uint256 horarioAtualizacao;
        bool existe;
    }

    struct EventoCorrida {
        uint256 indice;
        TipoEvento tipo;
        address autor;
        uint256 horario;
        string referencia;
        string detalhes;
    }

    // =====================================================
    // ESTRUTURAS FINANCEIRAS
    // =====================================================

    struct ReservaFinanceira {
        address cliente;
        uint256 valorTotal;
        uint256 quantidadeTrechos;
        uint256 horarioPartida;
        bool existe;
        bool finalizada;
        bool cancelada;
    }

    struct TrechoFinanceiro {
        bytes32 idCorrida;
        address motorista;
        uint256 valor;
        EstadoTrechoFinanceiro estado;
        bool concluido;
    }

    // Uma avaliação por participante e por corrida.
    struct Avaliacao {
        address avaliador;
        address avaliado;
        uint8 nota; // Escala de 1 a 5.
        string comentario; // Opcional; conteúdo público na blockchain.
        uint256 horario;
        bool existe;
        bool contestada;
        bool contestacaoAnalisada;
        bool contestacaoAceita;
        bool removida;
        string motivoContestacao;
        string motivoRemocao;
    }

    // =====================================================
    // ADMINISTRAÇÃO E PERMISSÕES
    // =====================================================

    address public administrador;

    // Mantido para preservar o modificador onlyRegistrador
    // e a consulta pública já existente no wrapper.
    mapping(address => bool) public registradoresAutorizados;

    // Nova associação: carteira corporativa -> empresa.
    mapping(address => string) public empresaPorRegistrador;

    modifier onlyAdministrador() {
        require(
            msg.sender == administrador,
            "Apenas administrador."
        );
        _;
    }

    modifier onlyRegistrador() {
        require(
            registradoresAutorizados[msg.sender],
            "Registrador nao autorizado."
        );
        _;
    }

    modifier onlyIdentidade() {
        require(
            identidadePorEndereco[msg.sender] != bytes32(0),
            "Identidade nao registrada."
        );
        _;
    }

    // =====================================================
    // IDENTIDADES DOS USUÁRIOS
    // =====================================================

    mapping(address => bytes32) public identidadePorEndereco;
    mapping(bytes32 => address) public enderecoPorIdentidade;

    // Hash do ID global -> carteira individual.
    mapping(bytes32 => address) public enderecoPorIdGlobal;

    // Carteira individual -> hash do ID global.
    mapping(address => bytes32) public idGlobalPorEndereco;

    event IdentidadeRegistrada(
        address indexed endereco,
        bytes32 indexed identidade
    );

    event UsuarioGlobalRegistrado(
        bytes32 indexed idGlobalHash,
        string idGlobal,
        address indexed carteira
    );

    function registrarIdentidade(bytes32 idIdentidade) external {

        require(
            idIdentidade != bytes32(0),
            "Identidade invalida."
        );

        require(
            identidadePorEndereco[msg.sender] == bytes32(0),
            "Endereco ja possui identidade."
        );

        require(
            enderecoPorIdentidade[idIdentidade] == address(0),
            "Identidade ja utilizada."
        );

        identidadePorEndereco[msg.sender] = idIdentidade;
        enderecoPorIdentidade[idIdentidade] = msg.sender;

        emit IdentidadeRegistrada(msg.sender, idIdentidade);
    }

    // Registra a associação entre o ID global e a carteira individual.
    // A chamada é feita pela carteira corporativa autorizada.
    function registrarUsuarioGlobal(
        string calldata idGlobal,
        address carteiraUsuario
    ) external onlyRegistrador {

        require(
            bytes(empresaPorRegistrador[msg.sender]).length > 0,
            "Registrador sem empresa vinculada."
        );

        require(
            bytes(idGlobal).length > 0,
            "ID global invalido."
        );

        require(
            carteiraUsuario != address(0),
            "Carteira invalida."
        );

        // O ID global precisa pertencer à empresa que está registrando.
        require(
            _idGlobalPertenceEmpresa(
                idGlobal,
                empresaPorRegistrador[msg.sender]
            ),
            "ID global nao pertence a empresa do registrador."
        );

        // A carteira precisa ter registrado sua identidade individual.
        require(
            identidadePorEndereco[carteiraUsuario] != bytes32(0),
            "Carteira sem identidade registrada."
        );

        bytes32 idHash = keccak256(bytes(idGlobal));

        address carteiraAtual = enderecoPorIdGlobal[idHash];
        bytes32 idAtual = idGlobalPorEndereco[carteiraUsuario];

        // Permite repetir a mesma operação em uma recuperação,
        // mas impede reassociações para outra carteira ou outro ID.
        require(
            carteiraAtual == address(0)
                || carteiraAtual == carteiraUsuario,
            "ID global ja associado a outra carteira."
        );

        require(
            idAtual == bytes32(0)
                || idAtual == idHash,
            "Carteira ja associada a outro ID global."
        );

        // A associação já existe e está correta: operação idempotente.
        if (
            carteiraAtual == carteiraUsuario
                && idAtual == idHash
        ) {
            return;
        }

        enderecoPorIdGlobal[idHash] = carteiraUsuario;
        idGlobalPorEndereco[carteiraUsuario] = idHash;

        emit UsuarioGlobalRegistrado(
            idHash,
            idGlobal,
            carteiraUsuario
        );
    }

    // Consulta a carteira associada a um ID global.
    function consultarEnderecoPorIdGlobal(
        string calldata idGlobal
    ) external view returns (address) {

        return enderecoPorIdGlobal[
            keccak256(bytes(idGlobal))
        ];
    }

    // O administrador mantém a permissão administrativa global que já possuía.
    // Registradores corporativos ficam restritos aos IDs da própria empresa.
    function _administradorOuEmpresaDaCorrida(
        string calldata idGlobal
    ) private view returns (bool) {

        if (msg.sender == administrador) {
            return true;
        }

        return _idGlobalPertenceEmpresa(
            idGlobal,
            empresaPorRegistrador[msg.sender]
        );
    }

    // Verifica se o ID começa exatamente com "EMPRESA:".
    function _idGlobalPertenceEmpresa(
        string calldata idGlobal,
        string storage empresa
    ) private pure returns (bool) {
    
        bytes memory id = bytes(idGlobal);
        bytes memory nomeEmpresa = bytes(empresa);
    
        // É necessário haver pelo menos um caractere após o separador.
        if (id.length <= nomeEmpresa.length + 1) {
            return false;
        }
    
        for (uint256 i = 0; i < nomeEmpresa.length; i++) {
            if (id[i] != nomeEmpresa[i]) {
                return false;
            }
        }
    
        // Verifica se o separador é ':'.
        return id[nomeEmpresa.length] == bytes1(0x3a);
    }

    // =====================================================
    // MOEDA DIGITAL
    // =====================================================

    mapping(address => uint256) public saldoDisponivel;
    mapping(address => uint256) public saldoComprometido;

    event CreditosEmitidos(
        address indexed destinatario,
        uint256 valor
    );

    event CreditosTransferidos(
        address indexed origem,
        address indexed destino,
        uint256 valor
    );

    function emitirCreditos(
        address destinatario,
        uint256 valor
    ) external onlyAdministrador {

        require(destinatario != address(0), "Endereco invalido.");
        require(valor > 0, "Valor deve ser positivo.");

        require(
            identidadePorEndereco[destinatario] != bytes32(0),
            "Destinatario sem identidade."
        );

        saldoDisponivel[destinatario] += valor;

        emit CreditosEmitidos(destinatario, valor);
    }

    function transferirCreditos(
        address destinatario,
        uint256 valor
    ) external onlyIdentidade {

        require(destinatario != address(0), "Endereco invalido.");
        require(valor > 0, "Valor deve ser positivo.");

        require(
            identidadePorEndereco[destinatario] != bytes32(0),
            "Destinatario sem identidade."
        );

        require(
            saldoDisponivel[msg.sender] >= valor,
            "Saldo insuficiente."
        );

        saldoDisponivel[msg.sender] -= valor;
        saldoDisponivel[destinatario] += valor;

        emit CreditosTransferidos(
            msg.sender,
            destinatario,
            valor
        );
    }

    function consultarSaldo(address usuario)
        external
        view
        returns (
            uint256 disponivel,
            uint256 comprometido,
            uint256 total
        )
    {
        disponivel = saldoDisponivel[usuario];
        comprometido = saldoComprometido[usuario];
        total = disponivel + comprometido;
    }

    // =====================================================
    // RESERVAS FINANCEIRAS POR TRECHO
    // =====================================================

    mapping(bytes32 => ReservaFinanceira) private reservasFinanceiras;
    mapping(bytes32 => TrechoFinanceiro[]) private trechosFinanceiros;

    // Créditos retidos pelo consórcio em cancelamentos tardios.
    uint256 public creditosRetidosConsorcio;

    event ReservaFinanceiraCriada(
        bytes32 indexed idReserva,
        address indexed cliente,
        uint256 valorTotal,
        uint256 quantidadeTrechos
    );

    event TrechoFinanceiroReservado(
        bytes32 indexed idReserva,
        uint256 indexed indice,
        bytes32 idCorrida,
        address indexed motorista,
        uint256 valor
    );

    event TrechoFinanceiroPago(
        bytes32 indexed idReserva,
        uint256 indexed indice,
        address indexed motorista,
        uint256 valor
    );

    event TrechoFinanceiroReembolsado(
        bytes32 indexed idReserva,
        uint256 indexed indice,
        address indexed cliente,
        uint256 valor
    );

    event AvisoCancelamentoTardio(
        bytes32 indexed idReserva,
        bytes32 indexed idCorrida,
        address indexed motorista,
        address cliente,
        uint256 valorRetido
    );

    event ReservaFinanceiraCancelada(
        bytes32 indexed idReserva,
        address indexed cliente,
        uint256 valorReembolsado,
        uint256 valorRetido
    );

    function reservarItinerario(
        bytes32 idReserva,
        bytes32[] calldata idsCorridas,
        address[] calldata motoristas,
        uint256[] calldata valores
    ) external onlyIdentidade {

        require(idReserva != bytes32(0), "Reserva invalida.");

        require(
            !reservasFinanceiras[idReserva].existe,
            "Reserva ja existente."
        );

        require(
            idsCorridas.length > 0
                && idsCorridas.length == motoristas.length
                && motoristas.length == valores.length,
            "Dados dos trechos invalidos."
        );

        uint256 total = 0;
        uint256 primeiraPartida = type(uint256).max;

        for (uint256 i = 0; i < valores.length; i++) {

            require(
                motoristas[i] != address(0)
                    && motoristas[i] != msg.sender,
                "Motorista invalido."
            );

            require(
                identidadePorEndereco[motoristas[i]] != bytes32(0),
                "Motorista sem identidade."
            );

            require(
                idsCorridas[i] != bytes32(0),
                "Corrida invalida."
            );

            require(
                corridas[idsCorridas[i]].existe,
                "Corrida inexistente."
            );

            require(
                motoristaPorCorrida[idsCorridas[i]] == motoristas[i],
                "Motorista nao corresponde a corrida."
            );

            require(
                corridas[idsCorridas[i]].estado == EstadoCorrida.PUBLICADA,
                "Corrida nao esta disponivel."
            );

            uint256 partida = corridas[idsCorridas[i]].horarioPartida;

            require(
                partida > block.timestamp,
                "Corrida ja iniciada."
            );

            require(
                valores[i] > 0,
                "Valor do trecho invalido."
            );

            if (partida < primeiraPartida) {
                primeiraPartida = partida;
            }

            total += valores[i];
        }

        require(
            saldoDisponivel[msg.sender] >= total,
            "Saldo insuficiente."
        );

        saldoDisponivel[msg.sender] -= total;
        saldoComprometido[msg.sender] += total;

        reservasFinanceiras[idReserva] = ReservaFinanceira({
            cliente: msg.sender,
            valorTotal: total,
            quantidadeTrechos: valores.length,
            horarioPartida: primeiraPartida,
            existe: true,
            finalizada: false,
            cancelada: false
        });

        for (uint256 i = 0; i < valores.length; i++) {

            trechosFinanceiros[idReserva].push(
                TrechoFinanceiro({
                    idCorrida: idsCorridas[i],
                    motorista: motoristas[i],
                    valor: valores[i],
                    estado: EstadoTrechoFinanceiro.COMPROMETIDO,
                    concluido: false
                })
            );

            emit TrechoFinanceiroReservado(
                idReserva,
                i,
                idsCorridas[i],
                motoristas[i],
                valores[i]
            );
        }

        emit ReservaFinanceiraCriada(
            idReserva,
            msg.sender,
            total,
            valores.length
        );
    }

    function concluirTrecho(
        bytes32 idReserva,
        uint256 indice
    ) external {

        ReservaFinanceira storage reserva =
            reservasFinanceiras[idReserva];

        if (!reserva.existe) {
            revert RequisitoNaoAtendido(1);
        }
        require(!reserva.cancelada, "Reserva cancelada.");
        require(!reserva.finalizada, "Reserva ja finalizada.");

        require(
            indice < trechosFinanceiros[idReserva].length,
            "Indice invalido."
        );

        TrechoFinanceiro storage trecho =
            trechosFinanceiros[idReserva][indice];

        require(
            msg.sender == trecho.motorista,
            "Somente o motorista do trecho pode confirmar."
        );

        require(
            trecho.estado == EstadoTrechoFinanceiro.COMPROMETIDO,
            "Trecho nao esta comprometido."
        );

        require(
            !trecho.concluido,
            "Trecho ja foi concluido."
        );

        // Registra a conclusão individual, sem transferir créditos.
        trecho.concluido = true;

        // Verifica se todos os motoristas já concluíram seus trechos.
        bool todosConcluidos = true;

        for (
            uint256 i = 0;
            i < trechosFinanceiros[idReserva].length;
            i++
        ) {
            if (!trechosFinanceiros[idReserva][i].concluido) {
                todosConcluidos = false;
                break;
            }
        }

        // Enquanto houver trecho pendente, nenhum pagamento é liberado.
        if (!todosConcluidos) {
            return;
        }

        // Todos concluíram: libera os pagamentos na mesma transação.
        reserva.finalizada = true;

        for (
            uint256 i = 0;
            i < trechosFinanceiros[idReserva].length;
            i++
        ) {

            TrechoFinanceiro storage trechoPago =
                trechosFinanceiros[idReserva][i];

            trechoPago.estado = EstadoTrechoFinanceiro.PAGO;

            saldoDisponivel[trechoPago.motorista] += trechoPago.valor;

            emit TrechoFinanceiroPago(
                idReserva,
                i,
                trechoPago.motorista,
                trechoPago.valor
            );
        }

        saldoComprometido[reserva.cliente] -= reserva.valorTotal;
    }

    function cancelarReserva(
        bytes32 idReserva
    ) external {

        _cancelarReserva(idReserva);
    }

    function _cancelarReserva(
        bytes32 idReserva
    ) private {

        ReservaFinanceira storage reserva =
            reservasFinanceiras[idReserva];

        if (!reserva.existe) {
            revert RequisitoNaoAtendido(1);
        }

        require(
            msg.sender == reserva.cliente,
            "Somente o cliente pode cancelar."
        );

        require(
            !reserva.cancelada && !reserva.finalizada,
            "Reserva nao pode ser cancelada."
        );

        require(
            block.timestamp < reserva.horarioPartida,
            "Itinerario ja iniciado."
        );

        uint256 quantidade =
            trechosFinanceiros[idReserva].length;

        // Não permite cancelar uma reserva que já tenha algum trecho pago
        // ou que tenha sido marcado como concluído.
        for (uint256 i = 0; i < quantidade; i++) {

            TrechoFinanceiro storage trecho =
                trechosFinanceiros[idReserva][i];

            require(
                trecho.estado == EstadoTrechoFinanceiro.COMPROMETIDO
                    && !trecho.concluido,
                "Trecho nao pode ser cancelado."
            );
        }

        bool cancelamentoTardio =
            reserva.horarioPartida - block.timestamp <= 24 hours;

        uint256 totalReembolsado = 0;
        uint256 totalRetido = 0;
        uint256 valorAcumulado = 0;

        for (uint256 i = 0; i < quantidade; i++) {

            TrechoFinanceiro storage trecho =
                trechosFinanceiros[idReserva][i];

            uint256 reembolso;

            if (cancelamentoTardio) {

                // Distribui os 80% proporcionalmente e evita
                // diferenças de arredondamento entre os trechos.
                uint256 limiteAnterior =
                    (valorAcumulado * 80) / 100;

                valorAcumulado += trecho.valor;

                uint256 limiteAtual =
                    (valorAcumulado * 80) / 100;

                reembolso = limiteAtual - limiteAnterior;

            } else {

                // Mais de 24 horas antes: reembolso integral.
                reembolso = trecho.valor;

                valorAcumulado += trecho.valor;
            }

            uint256 retido = trecho.valor - reembolso;

            trecho.estado = EstadoTrechoFinanceiro.REEMBOLSADO;

            totalReembolsado += reembolso;
            totalRetido += retido;

            emit TrechoFinanceiroReembolsado(
                idReserva,
                i,
                reserva.cliente,
                reembolso
            );

            if (retido > 0) {

                emit AvisoCancelamentoTardio(
                    idReserva,
                    trecho.idCorrida,
                    trecho.motorista,
                    reserva.cliente,
                    retido
                );
            }
        }

        reserva.cancelada = true;

        saldoComprometido[reserva.cliente] -= reserva.valorTotal;
        saldoDisponivel[reserva.cliente] += totalReembolsado;

        creditosRetidosConsorcio += totalRetido;

        emit ReservaFinanceiraCancelada(
            idReserva,
            reserva.cliente,
            totalReembolsado,
            totalRetido
        );_cancelarReserva
    }

    function consultarReservaFinanceira(bytes32 idReserva)
        external
        view
        returns (
            address clienteReserva,
            uint256 valorTotal,
            uint256 quantidadeTrechos,
            bool existe
        )
    {
        ReservaFinanceira storage reserva =
            reservasFinanceiras[idReserva];

        return (
            reserva.cliente,
            reserva.valorTotal,
            reserva.quantidadeTrechos,
            reserva.existe
        );
    }

    function consultarTrechoFinanceiro(
        bytes32 idReserva,
        uint256 indice
    )
        external
        view
        returns (
            bytes32 idCorrida,
            address motoristaTrecho,
            uint256 valor,
            EstadoTrechoFinanceiro estado
        )
    {
        require(
            indice < trechosFinanceiros[idReserva].length,
            "Indice invalido."
        );

        TrechoFinanceiro storage trecho =
            trechosFinanceiros[idReserva][indice];

        return (
            trecho.idCorrida,
            trecho.motorista,
            trecho.valor,
            trecho.estado
        );
    }

    // =====================================================
    // CORRIDAS
    // =====================================================

    mapping(bytes32 => Corrida) private corridas;
    mapping(bytes32 => EventoCorrida[]) private historicoCorridas;

    // Participantes vinculados à corrida. O motorista é definido na publicação;
    // passageiros entram após a confirmação da reserva.
    mapping(bytes32 => address) public motoristaPorCorrida;
    mapping(bytes32 => mapping(address => bool)) public participanteAtivo;
    mapping(bytes32 => mapping(address => bool)) private participanteJaAdicionado;
    mapping(bytes32 => address[]) private participantesPorCorrida;

    // Avaliações indexadas pela corrida, avaliador e avaliado.
    // Isso permite ao motorista avaliar cada passageiro separadamente.
    mapping(bytes32 => mapping(address => mapping(address => Avaliacao)))
        private avaliacoesPorCorrida;
    mapping(bytes32 => mapping(address => mapping(address => bool)))
        private avaliacaoJaRegistrada;
    mapping(address => uint256) public somaNotasRecebidas;
    mapping(address => uint256) public quantidadeAvaliacoesRecebidas;

    uint256 public quantidadeCorridas;

    event CorridaRegistrada(
        bytes32 indexed idCorrida,
        string idGlobal
    );

    event EventoRegistrado(
        bytes32 indexed idCorrida,
        uint256 indice,
        TipoEvento tipo,
        address autor
    );

    event PermissaoAlterada(
        address indexed registrador,
        bool autorizado
    );

    event EmpresaDoRegistradorAlterada(
        address indexed registrador,
        string empresa
    );

    constructor() {
        administrador = msg.sender;
        registradoresAutorizados[msg.sender] = true;
    }

    // Agora cada registrador autorizado fica vinculado a uma empresa.
    function autorizarRegistrador(
        address registrador,
        string calldata empresa
    ) external onlyAdministrador {

        if (registrador == address(0))
            revert RequisitoNaoAtendido(100);

        if (bytes(empresa).length == 0)
            revert RequisitoNaoAtendido(101);

        if (registradoresAutorizados[registrador])
            revert RequisitoNaoAtendido(102);

        registradoresAutorizados[registrador] = true;
        empresaPorRegistrador[registrador] = empresa;

        emit PermissaoAlterada(registrador, true);
        emit EmpresaDoRegistradorAlterada(registrador, empresa);
    }

    function revogarRegistrador(
        address registrador
    ) external onlyAdministrador {

        registradoresAutorizados[registrador] = false;
        delete empresaPorRegistrador[registrador];

        emit PermissaoAlterada(registrador, false);
        emit EmpresaDoRegistradorAlterada(registrador, "");
    }

    function transferirAdministracao(
        address novoAdministrador
    ) external onlyAdministrador {

        if (novoAdministrador == address(0))
            revert RequisitoNaoAtendido(103);

        administrador = novoAdministrador;
    }

    function registrarCorrida(
        string calldata idGlobal,
        string calldata idMotorista,
        string calldata origem,
        string calldata destino,
        uint256 horarioPartida,
        uint256 quantidadeAssentos,
        uint256 preco
    ) external onlyRegistrador {

        if (bytes(idGlobal).length == 0)
            revert RequisitoNaoAtendido(104);

        if (bytes(idMotorista).length == 0)
            revert RequisitoNaoAtendido(105);

        if (bytes(origem).length == 0)
            revert RequisitoNaoAtendido(106);

        if (bytes(destino).length == 0)
            revert RequisitoNaoAtendido(107);

        if (quantidadeAssentos == 0)
            revert RequisitoNaoAtendido(108);

        // O registrador só pode publicar corridas da própria empresa.
        if (!_administradorOuEmpresaDaCorrida(idGlobal))
            revert RequisitoNaoAtendido(109);

        bytes32 id = keccak256(bytes(idGlobal));

        if (corridas[id].existe)
            revert RequisitoNaoAtendido(110);

        // O motorista precisa ter identidade e associação global registradas.
        if (!_administradorOuEmpresaDaCorrida(idMotorista))
            revert RequisitoNaoAtendido(111);

        address carteiraMotorista = enderecoPorIdGlobal[
            keccak256(bytes(idMotorista))
        ];
        if (
            carteiraMotorista == address(0)
                || identidadePorEndereco[carteiraMotorista] == bytes32(0)
        )
            revert RequisitoNaoAtendido(112);

        corridas[id] = Corrida({
            idGlobal: idGlobal,
            idMotorista: idMotorista,
            origem: origem,
            destino: destino,
            horarioPartida: horarioPartida,
            quantidadeAssentos: quantidadeAssentos,
            preco: preco,
            estado: EstadoCorrida.PUBLICADA,
            horarioCriacao: block.timestamp,
            horarioAtualizacao: block.timestamp,
            existe: true
        });

        quantidadeCorridas++;

        motoristaPorCorrida[id] = carteiraMotorista;
        participanteAtivo[id][carteiraMotorista] = true;
        participanteJaAdicionado[id][carteiraMotorista] = true;
        participantesPorCorrida[id].push(carteiraMotorista);

        _adicionarEvento(
            id,
            TipoEvento.CORRIDA_PUBLICADA,
            "",
            "Corrida publicada."
        );

        emit CorridaRegistrada(id, idGlobal);
    }

    function registrarEventoCorrida(
        string calldata idGlobal,
        TipoEvento tipo,
        string calldata referencia,
        string calldata detalhes
    ) external onlyRegistrador {

        bytes32 id = keccak256(bytes(idGlobal));

        if (!corridas[id].existe)
            revert RequisitoNaoAtendido(113);
        
        if (!_administradorOuEmpresaDaCorrida(idGlobal))
            revert RequisitoNaoAtendido(114);
        
        if (tipo == TipoEvento.CORRIDA_PUBLICADA)
            revert RequisitoNaoAtendido(115);

        // Avaliações terão funções próprias, assinadas pelos usuários.
        if (
            tipo == TipoEvento.AVALIACAO_REGISTRADA
                || tipo == TipoEvento.AVALIACAO_CONTESTADA
                || tipo == TipoEvento.AVALIACAO_REMOVIDA
        )
            revert RequisitoNaoAtendido(116);

        _validarEAtualizarEstado(id, tipo);

        _adicionarEvento(id, tipo, referencia, detalhes);
    }

    function _validarEAtualizarEstado(
        bytes32 id,
        TipoEvento tipo
    ) private {

        EstadoCorrida estado = corridas[id].estado;

        if (tipo == TipoEvento.CORRIDA_INICIADA) {

            if (estado != EstadoCorrida.PUBLICADA)
                revert RequisitoNaoAtendido(117);

            corridas[id].estado = EstadoCorrida.EM_ANDAMENTO;

        } else if (tipo == TipoEvento.CORRIDA_CANCELADA) {

            if (estado != EstadoCorrida.PUBLICADA)
                revert RequisitoNaoAtendido(118);

            corridas[id].estado = EstadoCorrida.CANCELADA;

        } else if (tipo == TipoEvento.CORRIDA_CONCLUIDA) {

            if (estado != EstadoCorrida.EM_ANDAMENTO)
                revert RequisitoNaoAtendido(119);

            corridas[id].estado = EstadoCorrida.CONCLUIDA;

        } else if (
            tipo == TipoEvento.RESERVA_SOLICITADA
            || tipo == TipoEvento.RESERVA_CONFIRMADA
            || tipo == TipoEvento.RESERVA_CANCELADA
            || tipo == TipoEvento.RESERVA_RECUSADA
        ) {

            if (estado != EstadoCorrida.PUBLICADA)
                revert RequisitoNaoAtendido(120);
        }

        corridas[id].horarioAtualizacao = block.timestamp;
    }

    function _adicionarEvento(
        bytes32 id,
        TipoEvento tipo,
        string memory referencia,
        string memory detalhes
    ) private {

        uint256 indice = historicoCorridas[id].length;

        historicoCorridas[id].push(
            EventoCorrida({
                indice: indice,
                tipo: tipo,
                autor: msg.sender,
                horario: block.timestamp,
                referencia: referencia,
                detalhes: detalhes
            })
        );

        emit EventoRegistrado(
            id,
            indice,
            tipo,
            msg.sender
        );
    }

    // =====================================================
    // PARTICIPANTES DA CORRIDA
    // =====================================================

    // Chamado pela carteira corporativa após a confirmação da reserva.
    function registrarParticipanteCorrida(
        string calldata idGlobal,
        string calldata idPassageiro
    ) external onlyRegistrador {
        bytes32 id = keccak256(bytes(idGlobal));
        
        if (!corridas[id].existe)
            revert RequisitoNaoAtendido(121);

        if (!_administradorOuEmpresaDaCorrida(idGlobal))
            revert RequisitoNaoAtendido(122);

        if (corridas[id].estado != EstadoCorrida.PUBLICADA)
            revert RequisitoNaoAtendido(123);

        address passageiro = enderecoPorIdGlobal[
            keccak256(bytes(idPassageiro))
        ];
        
        if (passageiro == address(0))
            revert RequisitoNaoAtendido(124);
        
        if (identidadePorEndereco[passageiro] == bytes32(0))
            revert RequisitoNaoAtendido(125);
        
        if (passageiro == motoristaPorCorrida[id])
            revert RequisitoNaoAtendido(126);

        if (participanteAtivo[id][passageiro])
            revert RequisitoNaoAtendido(127);

        participanteAtivo[id][passageiro] = true;
        if (!participanteJaAdicionado[id][passageiro]) {
            participanteJaAdicionado[id][passageiro] = true;
            participantesPorCorrida[id].push(passageiro);
        }
    }

    // Permite desfazer a participação quando a reserva é cancelada antes
    // do início da corrida. O registro histórico do endereço é preservado.
    function removerParticipanteCorrida(
        string calldata idGlobal,
        string calldata idPassageiro
    ) external onlyRegistrador {
        bytes32 id = keccak256(bytes(idGlobal));
        
        if (!corridas[id].existe)
            revert RequisitoNaoAtendido(128);
        
        if (!_administradorOuEmpresaDaCorrida(idGlobal))
            revert RequisitoNaoAtendido(129);
        
        if (corridas[id].estado != EstadoCorrida.PUBLICADA)
            revert RequisitoNaoAtendido(130);

        address passageiro = enderecoPorIdGlobal[
            keccak256(bytes(idPassageiro))
        ];
        
        if (passageiro == address(0))
            revert RequisitoNaoAtendido(131);
        
        if (
            passageiro == motoristaPorCorrida[id]
                || !participanteAtivo[id][passageiro]
        )
            revert RequisitoNaoAtendido(132);

        participanteAtivo[id][passageiro] = false;
    }

    function consultarQuantidadeParticipantes(string calldata idGlobal)
        external view returns (uint256)
    {
        return participantesPorCorrida[keccak256(bytes(idGlobal))].length;
    }

    function consultarParticipanteCorrida(
        string calldata idGlobal,
        uint256 indice
    ) external view returns (address carteira, bool ativo) {
        bytes32 id = keccak256(bytes(idGlobal));
        
        if (indice >= participantesPorCorrida[id].length)
            revert RequisitoNaoAtendido(133);

        carteira = participantesPorCorrida[id][indice];
        ativo = participanteAtivo[id][carteira];
    }

    function verificarParticipanteCorrida(
        string calldata idGlobal,
        address participante
    ) external view returns (bool) {
        return participanteAtivo[keccak256(bytes(idGlobal))][participante];
    }

    // =====================================================
    // AVALIAÇÕES BILATERAIS E REPUTAÇÃO
    // =====================================================

    // O passageiro avalia o motorista e o motorista avalia um passageiro.
    // Comentário é opcional e limitado a 500 bytes para controlar o custo.
    function registrarAvaliacao(
        string calldata idGlobal,
        string calldata idAvaliado,
        uint8 nota,
        string calldata comentario
    ) external onlyIdentidade {
        bytes32 id = keccak256(bytes(idGlobal));
        
        if (!corridas[id].existe)
            revert RequisitoNaoAtendido(134);
        
        if (corridas[id].estado != EstadoCorrida.CONCLUIDA)
            revert RequisitoNaoAtendido(135);
        
        if (nota < 1 || nota > 5)
            revert RequisitoNaoAtendido(136);
        
        if (bytes(comentario).length > 500)
            revert RequisitoNaoAtendido(137);
        
        if (!participanteAtivo[id][msg.sender])
            revert RequisitoNaoAtendido(138);
        
        address avaliado = enderecoPorIdGlobal[
            keccak256(bytes(idAvaliado))
        ];
        
        if (avaliado == address(0))
            revert RequisitoNaoAtendido(139);
        
        if (avaliado == msg.sender)
            revert RequisitoNaoAtendido(140);
        
        if (!participanteAtivo[id][avaliado])
            revert RequisitoNaoAtendido(141);

        address motorista = motoristaPorCorrida[id];
        bool avaliacaoValida =
            (msg.sender == motorista && avaliado != motorista)
            || (avaliado == motorista && msg.sender != motorista);
        
        if (!avaliacaoValida)
            revert RequisitoNaoAtendido(142);
        
        if (avaliacaoJaRegistrada[id][msg.sender][avaliado])
            revert RequisitoNaoAtendido(143);

        avaliacaoJaRegistrada[id][msg.sender][avaliado] = true;
        avaliacoesPorCorrida[id][msg.sender][avaliado] = Avaliacao({
            avaliador: msg.sender,
            avaliado: avaliado,
            nota: nota,
            comentario: comentario,
            horario: block.timestamp,
            existe: true,
            contestada: false,
            contestacaoAnalisada: false,
            contestacaoAceita: false,
            removida: false,
            motivoContestacao: "",
            motivoRemocao: ""
        });

        somaNotasRecebidas[avaliado] += nota;
        quantidadeAvaliacoesRecebidas[avaliado]++;

        _adicionarEvento(
            id,
            TipoEvento.AVALIACAO_REGISTRADA,
            idAvaliado,
            string.concat("Avaliacao registrada. Nota: ", _uintParaString(nota))
        );
    }

    // Apenas a pessoa avaliada pode contestar a avaliação recebida.
    // A contestação não remove automaticamente a nota.
    function contestarAvaliacao(
        string calldata idGlobal,
        address avaliador,
        string calldata motivo
    ) external onlyIdentidade {
        bytes32 id = keccak256(bytes(idGlobal));
        Avaliacao storage avaliacao = avaliacoesPorCorrida[id][avaliador][msg.sender];
        
        if (!avaliacao.existe || avaliacao.removida)
            revert RequisitoNaoAtendido(144);
        
        if (avaliacao.avaliado != msg.sender)
            revert RequisitoNaoAtendido(145);
        
        if (avaliacao.contestada)
            revert RequisitoNaoAtendido(146);
        
        if (bytes(motivo).length == 0 || bytes(motivo).length > 500)
            revert RequisitoNaoAtendido(147);

        avaliacao.contestada = true;
        avaliacao.motivoContestacao = motivo;

        _adicionarEvento(
            id,
            TipoEvento.AVALIACAO_CONTESTADA,
            "",
            motivo
        );
    }

    // O administrador analisa a contestação. Se aceita, a avaliação é
    // marcada como removida e deixa de compor a reputação, mas permanece
    // consultável no histórico para auditoria.
    function analisarContestacaoAvaliacao(
        string calldata idGlobal,
        address avaliador,
        address avaliado,
        bool aceitar,
        string calldata justificativa
    ) external onlyAdministrador {
        bytes32 id = keccak256(bytes(idGlobal));
        Avaliacao storage avaliacao = avaliacoesPorCorrida[id][avaliador][avaliado];
        
        if (!avaliacao.existe || !avaliacao.contestada)
            revert RequisitoNaoAtendido(148);
        
        if (avaliacao.contestacaoAnalisada)
            revert RequisitoNaoAtendido(149);
        
        if (bytes(justificativa).length == 0 || bytes(justificativa).length > 500)
            revert RequisitoNaoAtendido(150);

        avaliacao.contestacaoAnalisada = true;
        avaliacao.contestacaoAceita = aceitar;

        if (aceitar) {
            _removerDaReputacao(avaliacao);
            avaliacao.removida = true;
            avaliacao.motivoRemocao = justificativa;
            _adicionarEvento(
                id,
                TipoEvento.AVALIACAO_REMOVIDA,
                "",
                justificativa
            );
        } else {
            _adicionarEvento(
                id,
                TipoEvento.AVALIACAO_CONTESTADA,
                "",
                string.concat("Contestacao rejeitada: ", justificativa)
            );
        }
    }

    // Remoção administrativa direta, por exemplo em caso de conteúdo ilícito.
    function removerAvaliacao(
        string calldata idGlobal,
        address avaliador,
        address avaliado,
        string calldata motivo
    ) external onlyAdministrador {
        bytes32 id = keccak256(bytes(idGlobal));
        Avaliacao storage avaliacao = avaliacoesPorCorrida[id][avaliador][avaliado];
        
        if (!avaliacao.existe || avaliacao.removida)
            revert RequisitoNaoAtendido(151);
        
        if (bytes(motivo).length == 0 || bytes(motivo).length > 500)
            revert RequisitoNaoAtendido(152);

        _removerDaReputacao(avaliacao);
        avaliacao.removida = true;
        avaliacao.motivoRemocao = motivo;

        _adicionarEvento(
            id,
            TipoEvento.AVALIACAO_REMOVIDA,
            "",
            motivo
        );
    }

    function _removerDaReputacao(Avaliacao storage avaliacao) private {
        somaNotasRecebidas[avaliacao.avaliado] -= avaliacao.nota;
        quantidadeAvaliacoesRecebidas[avaliacao.avaliado]--;
    }

    function consultarAvaliacao(
        string calldata idGlobal,
        address avaliador,
        address carteiraAvaliado
    ) external view returns (
        address avaliado,
        uint8 nota,
        string memory comentario,
        uint256 horario,
        bool existe,
        bool removida
    ) {
        Avaliacao storage a = avaliacoesPorCorrida[
            keccak256(bytes(idGlobal))
        ][avaliador][carteiraAvaliado];
        return (
            a.avaliado,
            a.nota,
            a.comentario,
            a.horario,
            a.existe,
            a.removida
        );
    }

    function consultarContestacaoAvaliacao(
        string calldata idGlobal,
        address avaliador,
        address avaliado
    ) external view returns (
        bool contestada,
        bool analisada,
        bool aceita,
        string memory motivoContestacao,
        string memory motivoRemocao
    ) {
        Avaliacao storage a = avaliacoesPorCorrida[
            keccak256(bytes(idGlobal))
        ][avaliador][avaliado];
        return (
            a.contestada,
            a.contestacaoAnalisada,
            a.contestacaoAceita,
            a.motivoContestacao,
            a.motivoRemocao
        );
    }

    // Média retornada em centésimos: 450 representa 4,50.
    function consultarReputacao(address usuario)
        external view returns (
            uint256 somaNotas,
            uint256 quantidade,
            uint256 mediaCentesimos
        )
    {
        somaNotas = somaNotasRecebidas[usuario];
        quantidade = quantidadeAvaliacoesRecebidas[usuario];
        if (quantidade > 0) {
            mediaCentesimos = (somaNotas * 100) / quantidade;
        }
    }

    function _uintParaString(uint256 valor)
        private pure returns (string memory)
    {
        if (valor == 0) return "0";
        uint256 temp = valor;
        uint256 digitos;
        while (temp != 0) {
            digitos++;
            temp /= 10;
        }
        bytes memory buffer = new bytes(digitos);
        while (valor != 0) {
            digitos--;
            buffer[digitos] = bytes1(uint8(48 + (valor % 10)));
            valor /= 10;
        }
        return string(buffer);
    }

    function consultarCorrida(string calldata idGlobal)
        external
        view
        returns (
            string memory,
            string memory,
            string memory,
            string memory,
            uint256,
            uint256,
            uint256,
            uint256,
            uint256,
            uint256
        )
    {
        Corrida storage c = corridas[
            keccak256(bytes(idGlobal))
        ];

        if (!c.existe)
            revert RequisitoNaoAtendido(153);

        return (
            c.idGlobal,
            c.idMotorista,
            c.origem,
            c.destino,
            c.horarioPartida,
            c.quantidadeAssentos,
            c.preco,
            uint256(c.estado),
            c.horarioCriacao,
            c.horarioAtualizacao
        );
    }

    function consultarQuantidadeEventos(string calldata idGlobal)
        external
        view
        returns (uint256)
    {
        return historicoCorridas[
            keccak256(bytes(idGlobal))
        ].length;
    }

    function consultarEventoCorrida(
        string calldata idGlobal,
        uint256 indice
    )
        external
        view
        returns (
            uint256,
            uint256,
            address,
            uint256,
            string memory,
            string memory
        )
    {
        EventoCorrida storage e = historicoCorridas[
            keccak256(bytes(idGlobal))
        ][indice];

        return (
            e.indice,
            uint256(e.tipo),
            e.autor,
            e.horario,
            e.referencia,
            e.detalhes
        );
    }

    function totalCorridas()
        external
        view
        returns (uint256)
    {
        return quantidadeCorridas;
    }

    function consultarEstadoCorrida(string calldata idGlobal)
        external
        view
        returns (uint256)
    {
        Corrida storage c = corridas[
            keccak256(bytes(idGlobal))
        ];

        if (!c.existe)
            revert RequisitoNaoAtendido(154);

        return uint256(c.estado);
    }

    function verificarCorrida(string calldata idGlobal)
        external
        view
        returns (bool)
    {
        return corridas[
            keccak256(bytes(idGlobal))
        ].existe;
    }
}
