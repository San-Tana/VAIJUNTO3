package vaijunto.src.Blockchain;

import io.reactivex.Flowable;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.Utf8String;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.abi.datatypes.generated.Uint8;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.RemoteCall;
import org.web3j.protocol.core.RemoteFunctionCall;
import org.web3j.protocol.core.methods.request.EthFilter;
import org.web3j.protocol.core.methods.response.BaseEventResponse;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tuples.generated.Tuple6;
import org.web3j.tx.Contract;
import org.web3j.tx.TransactionManager;
import org.web3j.tx.gas.ContractGasProvider;

/**
 * <p>Auto generated code.
 * <p><strong>Do not modify!</strong>
 * <p>Please use the <a href="https://docs.web3j.io/command_line.html">web3j command line tools</a>,
 * or the org.web3j.codegen.SolidityFunctionWrapperGenerator in the 
 * <a href="https://github.com/LFDT-web3j/web3j/tree/main/codegen">codegen module</a> to update.
 *
 * <p>Generated with web3j version 1.9.0.
 */
@SuppressWarnings("rawtypes")
@Generated("org.web3j.codegen.SolidityFunctionWrapperGenerator")
public class RegistroOcorrencias extends Contract {
    public static final String BINARY = "60a060405234801561001057600080fd5b50604051610ebb380380610ebb83398101604081905261002f9161009a565b6001600160a01b0381166100895760405162461bcd60e51b815260206004820152601c60248201527f436f6e747261746f207072696e636970616c20696e76616c69646f2e00000000604482015260640160405180910390fd5b6001600160a01b03166080526100ca565b6000602082840312156100ac57600080fd5b81516001600160a01b03811681146100c357600080fd5b9392505050565b608051610dc16100fa600039600081816101df015281816102b1015281816103f001526104cd0152610dc16000f3fe608060405234801561001057600080fd5b50600436106100415760003560e01c806325322b0e146100465780635b118fb014610062578063ded39a5d14610075575b600080fd5b61004f60005481565b6040519081526020015b60405180910390f35b61004f61007036600461092d565b61009a565b6100886100833660046109ec565b610788565b60405161005996959493929190610a61565b6000600160ff891611156100e65760405162461bcd60e51b815260206004820152600e60248201526d2a34b8379034b73b30b634b2379760911b60448201526064015b60405180910390fd5b856101275760405162461bcd60e51b815260206004820152601160248201527021b7b93934b2309034b73b30b634b2309760791b60448201526064016100dd565b836101745760405162461bcd60e51b815260206004820152601d60248201527f5573756172696f2072656c6163696f6e61646f20696e76616c69646f2e00000060448201526064016100dd565b811580159061018557506101f48211155b6101c75760405162461bcd60e51b81526020600482015260136024820152722232b9b1b934b1b0b79034b73b30b634b2309760691b60448201526064016100dd565b60405163e84e701960e01b81523360048201526000907f00000000000000000000000000000000000000000000000000000000000000006001600160a01b03169063e84e701990602401602060405180830381865afa15801561022e573d6000803e3d6000fd5b505050506040513d601f19601f820116820180604052508101906102529190610ad5565b036102975760405162461bcd60e51b815260206004820152601560248201527420baba37b91039b2b69034b232b73a34b230b2329760591b60448201526064016100dd565b6040516358fd560d60e01b81526000906001600160a01b037f000000000000000000000000000000000000000000000000000000000000000016906358fd560d906102e89089908990600401610b17565b602060405180830381865afa158015610305573d6000803e3d6000fd5b505050506040513d601f19601f820116820180604052508101906103299190610b33565b90506001600160a01b0381166103815760405162461bcd60e51b815260206004820152601760248201527f5573756172696f206e616f20656e636f6e747261646f2e00000000000000000060448201526064016100dd565b336001600160a01b038216036103d95760405162461bcd60e51b815260206004820152601d60248201527f5573756172696f2072656c6163696f6e61646f20696e76616c69646f2e00000060448201526064016100dd565b60405163d85e865b60e01b81526001600160a01b037f0000000000000000000000000000000000000000000000000000000000000000169063d85e865b90610429908b908b903390600401610b63565b602060405180830381865afa158015610446573d6000803e3d6000fd5b505050506040513d601f19601f8201168201806040525081019061046a9190610b8f565b6104b65760405162461bcd60e51b815260206004820152601f60248201527f4175746f72206e616f2070617274696369706120646120636f72726964612e0060448201526064016100dd565b60405163d85e865b60e01b81526001600160a01b037f0000000000000000000000000000000000000000000000000000000000000000169063d85e865b90610506908b908b908690600401610b63565b602060405180830381865afa158015610523573d6000803e3d6000fd5b505050506040513d601f19601f820116820180604052508101906105479190610b8f565b61059d5760405162461bcd60e51b815260206004820152602160248201527f5573756172696f206e616f2070617274696369706120646120636f72726964616044820152601760f91b60648201526084016100dd565b600080600081546105ad90610bb1565b91905081905590506040518060c001604052808b60ff1660018111156105d5576105d5610a05565b60018111156105e6576105e6610a05565b81526020018a8a8080601f016020809104026020016040519081016040528093929190818152602001838380828437600092019190915250505090825250336020808301919091526001600160a01b0385166040808401919091528051601f8901839004830281018301909152878152606090920191908890889081908401838280828437600092018290525093855250504260209384015250838152600191829052604090208251815491929091839160ff199091169083818111156106af576106af610a05565b0217905550602082015160018201906106c89082610c84565b5060408201516002820180546001600160a01b039283166001600160a01b0319918216179091556060840151600384018054919093169116179055608082015160048201906107179082610c84565b5060a08201518160050155905050816001600160a01b0316336001600160a01b0316827f5068a308f811a3786987ce775e68ca26234930631222f1e90a564e9fe75f38e78d8d8d8b8b4260405161077396959493929190610d47565b60405180910390a49998505050505050505050565b60016020819052600091825260409091208054918101805460ff909316926107af90610bee565b80601f01602080910402602001604051908101604052809291908181526020018280546107db90610bee565b80156108285780601f106107fd57610100808354040283529160200191610828565b820191906000526020600020905b81548152906001019060200180831161080b57829003601f168201915b5050506002840154600385015460048601805495966001600160a01b039384169692909316945091925061085b90610bee565b80601f016020809104026020016040519081016040528092919081815260200182805461088790610bee565b80156108d45780601f106108a9576101008083540402835291602001916108d4565b820191906000526020600020905b8154815290600101906020018083116108b757829003601f168201915b5050505050908060050154905086565b60008083601f8401126108f657600080fd5b50813567ffffffffffffffff81111561090e57600080fd5b60208301915083602082850101111561092657600080fd5b9250929050565b60008060008060008060006080888a03121561094857600080fd5b873560ff8116811461095957600080fd5b9650602088013567ffffffffffffffff81111561097557600080fd5b6109818a828b016108e4565b909750955050604088013567ffffffffffffffff8111156109a157600080fd5b6109ad8a828b016108e4565b909550935050606088013567ffffffffffffffff8111156109cd57600080fd5b6109d98a828b016108e4565b989b979a50959850939692959293505050565b6000602082840312156109fe57600080fd5b5035919050565b634e487b7160e01b600052602160045260246000fd5b6000815180845260005b81811015610a4157602081850181015186830182015201610a25565b506000602082860101526020601f19601f83011685010191505092915050565b600060028810610a8157634e487b7160e01b600052602160045260246000fd5b87825260c06020830152610a9860c0830188610a1b565b6001600160a01b038781166040850152861660608401528281036080840152610ac18186610a1b565b9150508260a0830152979650505050505050565b600060208284031215610ae757600080fd5b5051919050565b81835281816020850137506000828201602090810191909152601f909101601f19169091010190565b602081526000610b2b602083018486610aee565b949350505050565b600060208284031215610b4557600080fd5b81516001600160a01b0381168114610b5c57600080fd5b9392505050565b604081526000610b77604083018587610aee565b905060018060a01b0383166020830152949350505050565b600060208284031215610ba157600080fd5b81518015158114610b5c57600080fd5b600060018201610bd157634e487b7160e01b600052601160045260246000fd5b5060010190565b634e487b7160e01b600052604160045260246000fd5b600181811c90821680610c0257607f821691505b602082108103610c2257634e487b7160e01b600052602260045260246000fd5b50919050565b601f821115610c7f5782821115610c7f57806000526020600020601f840160051c6020851015610c56575060005b90810190601f840160051c0360005b81811015610c7b57600083820155600101610c65565b5050505b505050565b815167ffffffffffffffff811115610c9e57610c9e610bd8565b610cb281610cac8454610bee565b84610c28565b6020601f821160018114610ce65760008315610cce5750848201515b600019600385901b1c1916600184901b178455610d40565b600084815260208120601f198516915b82811015610d165787850151825560209485019460019092019101610cf6565b5084821015610d345786840151600019600387901b60f8161c191681555b505060018360011b0184555b5050505050565b60ff87168152608060208201526000610d64608083018789610aee565b8281036040840152610d77818688610aee565b91505082606083015297965050505050505056fea2646970667358221220b4aa51acb3286130dec2384131d94697dce046d3902649ed358910eb7435776964736f6c63430008270033";

    private static String librariesLinkedBinary;

    public static final String FUNC_REGISTRAR = "registrar";

    public static final String FUNC_REGISTROS = "registros";

    public static final String FUNC_TOTALREGISTROS = "totalRegistros";

    public static final Event REGISTROPUBLICADO_EVENT = new Event("RegistroPublicado", 
            Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>(true) {}, new TypeReference<Uint8>() {}, new TypeReference<Utf8String>() {}, new TypeReference<Address>(true) {}, new TypeReference<Address>(true) {}, new TypeReference<Utf8String>() {}, new TypeReference<Uint256>() {}));
    ;

    @Deprecated
    protected RegistroOcorrencias(String contractAddress, Web3j web3j, Credentials credentials,
            BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    protected RegistroOcorrencias(String contractAddress, Web3j web3j, Credentials credentials,
            ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, credentials, contractGasProvider);
    }

    @Deprecated
    protected RegistroOcorrencias(String contractAddress, Web3j web3j,
            TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    protected RegistroOcorrencias(String contractAddress, Web3j web3j,
            TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public static List<RegistroPublicadoEventResponse> getRegistroPublicadoEvents(
            TransactionReceipt transactionReceipt) {
        List<Contract.EventValuesWithLog> valueList = staticExtractEventParametersWithLog(REGISTROPUBLICADO_EVENT, transactionReceipt);
        ArrayList<RegistroPublicadoEventResponse> responses = new ArrayList<RegistroPublicadoEventResponse>(valueList.size());
        for (Contract.EventValuesWithLog eventValues : valueList) {
            RegistroPublicadoEventResponse typedResponse = new RegistroPublicadoEventResponse();
            typedResponse.log = eventValues.getLog();
            typedResponse.id = (BigInteger) eventValues.getIndexedValues().get(0).getValue();
            typedResponse.autor = (String) eventValues.getIndexedValues().get(1).getValue();
            typedResponse.usuarioRelacionado = (String) eventValues.getIndexedValues().get(2).getValue();
            typedResponse.tipo = (BigInteger) eventValues.getNonIndexedValues().get(0).getValue();
            typedResponse.idCorrida = (String) eventValues.getNonIndexedValues().get(1).getValue();
            typedResponse.descricao = (String) eventValues.getNonIndexedValues().get(2).getValue();
            typedResponse.horario = (BigInteger) eventValues.getNonIndexedValues().get(3).getValue();
            responses.add(typedResponse);
        }
        return responses;
    }

    public static RegistroPublicadoEventResponse getRegistroPublicadoEventFromLog(Log log) {
        Contract.EventValuesWithLog eventValues = staticExtractEventParametersWithLog(REGISTROPUBLICADO_EVENT, log);
        RegistroPublicadoEventResponse typedResponse = new RegistroPublicadoEventResponse();
        typedResponse.log = log;
        typedResponse.id = (BigInteger) eventValues.getIndexedValues().get(0).getValue();
        typedResponse.autor = (String) eventValues.getIndexedValues().get(1).getValue();
        typedResponse.usuarioRelacionado = (String) eventValues.getIndexedValues().get(2).getValue();
        typedResponse.tipo = (BigInteger) eventValues.getNonIndexedValues().get(0).getValue();
        typedResponse.idCorrida = (String) eventValues.getNonIndexedValues().get(1).getValue();
        typedResponse.descricao = (String) eventValues.getNonIndexedValues().get(2).getValue();
        typedResponse.horario = (BigInteger) eventValues.getNonIndexedValues().get(3).getValue();
        return typedResponse;
    }

    public Flowable<RegistroPublicadoEventResponse> registroPublicadoEventFlowable(
            EthFilter filter) {
        return web3j.ethLogFlowable(filter).map(log -> getRegistroPublicadoEventFromLog(log));
    }

    public Flowable<RegistroPublicadoEventResponse> registroPublicadoEventFlowable(
            DefaultBlockParameter startBlock, DefaultBlockParameter endBlock) {
        EthFilter filter = new EthFilter(startBlock, endBlock, getContractAddress());
        filter.addSingleTopic(EventEncoder.encode(REGISTROPUBLICADO_EVENT));
        return registroPublicadoEventFlowable(filter);
    }

    public RemoteFunctionCall<TransactionReceipt> registrar(BigInteger tipo, String idCorrida,
            String idUsuarioRelacionado, String descricao) {
        final Function function = new Function(
                FUNC_REGISTRAR, 
                Arrays.<Type>asList(new org.web3j.abi.datatypes.generated.Uint8(tipo), 
                new org.web3j.abi.datatypes.Utf8String(idCorrida), 
                new org.web3j.abi.datatypes.Utf8String(idUsuarioRelacionado), 
                new org.web3j.abi.datatypes.Utf8String(descricao)), 
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<Tuple6<BigInteger, String, String, String, String, BigInteger>> registros(
            BigInteger param0) {
        final Function function = new Function(FUNC_REGISTROS, 
                Arrays.<Type>asList(new org.web3j.abi.datatypes.generated.Uint256(param0)), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint8>() {}, new TypeReference<Utf8String>() {}, new TypeReference<Address>() {}, new TypeReference<Address>() {}, new TypeReference<Utf8String>() {}, new TypeReference<Uint256>() {}));
        return new RemoteFunctionCall<Tuple6<BigInteger, String, String, String, String, BigInteger>>(function,
                new Callable<Tuple6<BigInteger, String, String, String, String, BigInteger>>() {
                    @Override
                    public Tuple6<BigInteger, String, String, String, String, BigInteger> call()
                            throws Exception {
                        List<Type> results = executeCallMultipleValueReturn(function);
                        return new Tuple6<BigInteger, String, String, String, String, BigInteger>(
                                (BigInteger) results.get(0).getValue(), 
                                (String) results.get(1).getValue(), 
                                (String) results.get(2).getValue(), 
                                (String) results.get(3).getValue(), 
                                (String) results.get(4).getValue(), 
                                (BigInteger) results.get(5).getValue());
                    }
                });
    }

    public RemoteFunctionCall<BigInteger> totalRegistros() {
        final Function function = new Function(FUNC_TOTALREGISTROS, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    @Deprecated
    public static RegistroOcorrencias load(String contractAddress, Web3j web3j,
            Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        return new RegistroOcorrencias(contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    @Deprecated
    public static RegistroOcorrencias load(String contractAddress, Web3j web3j,
            TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        return new RegistroOcorrencias(contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    public static RegistroOcorrencias load(String contractAddress, Web3j web3j,
            Credentials credentials, ContractGasProvider contractGasProvider) {
        return new RegistroOcorrencias(contractAddress, web3j, credentials, contractGasProvider);
    }

    public static RegistroOcorrencias load(String contractAddress, Web3j web3j,
            TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        return new RegistroOcorrencias(contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public static RemoteCall<RegistroOcorrencias> deploy(Web3j web3j, Credentials credentials,
            ContractGasProvider contractGasProvider, String enderecoContratoPrincipal) {
        String encodedConstructor = FunctionEncoder.encodeConstructor(Arrays.<Type>asList(new org.web3j.abi.datatypes.Address(160, enderecoContratoPrincipal)));
        return deployRemoteCall(RegistroOcorrencias.class, web3j, credentials, contractGasProvider, getDeploymentBinary(), encodedConstructor);
    }

    public static RemoteCall<RegistroOcorrencias> deploy(Web3j web3j,
            TransactionManager transactionManager, ContractGasProvider contractGasProvider,
            String enderecoContratoPrincipal) {
        String encodedConstructor = FunctionEncoder.encodeConstructor(Arrays.<Type>asList(new org.web3j.abi.datatypes.Address(160, enderecoContratoPrincipal)));
        return deployRemoteCall(RegistroOcorrencias.class, web3j, transactionManager, contractGasProvider, getDeploymentBinary(), encodedConstructor);
    }

    @Deprecated
    public static RemoteCall<RegistroOcorrencias> deploy(Web3j web3j, Credentials credentials,
            BigInteger gasPrice, BigInteger gasLimit, String enderecoContratoPrincipal) {
        String encodedConstructor = FunctionEncoder.encodeConstructor(Arrays.<Type>asList(new org.web3j.abi.datatypes.Address(160, enderecoContratoPrincipal)));
        return deployRemoteCall(RegistroOcorrencias.class, web3j, credentials, gasPrice, gasLimit, getDeploymentBinary(), encodedConstructor);
    }

    @Deprecated
    public static RemoteCall<RegistroOcorrencias> deploy(Web3j web3j,
            TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit,
            String enderecoContratoPrincipal) {
        String encodedConstructor = FunctionEncoder.encodeConstructor(Arrays.<Type>asList(new org.web3j.abi.datatypes.Address(160, enderecoContratoPrincipal)));
        return deployRemoteCall(RegistroOcorrencias.class, web3j, transactionManager, gasPrice, gasLimit, getDeploymentBinary(), encodedConstructor);
    }

    public static void linkLibraries(List<Contract.LinkReference> references) {
        librariesLinkedBinary = linkBinaryWithReferences(BINARY, references);
    }

    private static String getDeploymentBinary() {
        if (librariesLinkedBinary != null) {
            return librariesLinkedBinary;
        } else {
            return BINARY;
        }
    }

    public static class RegistroPublicadoEventResponse extends BaseEventResponse {
        public BigInteger id;

        public String autor;

        public String usuarioRelacionado;

        public BigInteger tipo;

        public String idCorrida;

        public String descricao;

        public BigInteger horario;
    }
}
