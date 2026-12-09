package vaijunto.src.Test;

import io.reactivex.Flowable;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.Utf8String;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.RemoteCall;
import org.web3j.protocol.core.RemoteFunctionCall;
import org.web3j.protocol.core.methods.request.EthFilter;
import org.web3j.protocol.core.methods.response.BaseEventResponse;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tuples.generated.Tuple4;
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
public class EventoTeste extends Contract {
    public static final String BINARY = "60806040526001600055348015601457600080fd5b50610b8a806100246000396000f3fe608060405234801561001057600080fd5b50600436106100415760003560e01c80630e9b8bd0146100465780638a065fa1146100795780638a986c0c14610097575b600080fd5b610060600480360381019061005b919061041d565b6100c7565b604051610070949392919061052a565b60405180910390f35b610081610204565b60405161008e9190610576565b60405180910390f35b6100b160048036038101906100ac91906105f6565b61021a565b6040516100be9190610576565b60405180910390f35b600080600060606000851180156100df575060005485105b61011e576040517f08c379a00000000000000000000000000000000000000000000000000000000081526004016101159061068f565b60405180910390fd5b600060016000878152602001908152602001600020905080600001548160010160009054906101000a900473ffffffffffffffffffffffffffffffffffffffff16826002015483600301808054610174906106de565b80601f01602080910402602001604051908101604052809291908181526020018280546101a0906106de565b80156101ed5780601f106101c2576101008083540402835291602001916101ed565b820191906000526020600020905b8154815290600101906020018083116101d057829003601f168201915b505050505090509450945094509450509193509193565b60006001600054610215919061073e565b905090565b6000808383905011610261576040517f08c379a0000000000000000000000000000000000000000000000000000000008152600401610258906107be565b60405180910390fd5b60008054905060405180608001604052808281526020013373ffffffffffffffffffffffffffffffffffffffff16815260200142815260200185858080601f016020809104026020016040519081016040528093929190818152602001838380828437600081840152601f19601f82011690508083019250505050505050815250600160008381526020019081526020016000206000820151816000015560208201518160010160006101000a81548173ffffffffffffffffffffffffffffffffffffffff021916908373ffffffffffffffffffffffffffffffffffffffff16021790555060408201518160020155606082015181600301908161036591906109cc565b5090505060008081548092919061037b90610a9e565b91905055503373ffffffffffffffffffffffffffffffffffffffff16817fb768f98d6589965b8ef87540e79d6b4d66013a4beaa43717dd82879f851b06684287876040516103cb93929190610b22565b60405180910390a38091505092915050565b600080fd5b600080fd5b6000819050919050565b6103fa816103e7565b811461040557600080fd5b50565b600081359050610417816103f1565b92915050565b600060208284031215610433576104326103dd565b5b600061044184828501610408565b91505092915050565b610453816103e7565b82525050565b600073ffffffffffffffffffffffffffffffffffffffff82169050919050565b600061048482610459565b9050919050565b61049481610479565b82525050565b600081519050919050565b600082825260208201905092915050565b60005b838110156104d45780820151818401526020810190506104b9565b60008484015250505050565b6000601f19601f8301169050919050565b60006104fc8261049a565b61050681856104a5565b93506105168185602086016104b6565b61051f816104e0565b840191505092915050565b600060808201905061053f600083018761044a565b61054c602083018661048b565b610559604083018561044a565b818103606083015261056b81846104f1565b905095945050505050565b600060208201905061058b600083018461044a565b92915050565b600080fd5b600080fd5b600080fd5b60008083601f8401126105b6576105b5610591565b5b8235905067ffffffffffffffff8111156105d3576105d2610596565b5b6020830191508360018202830111156105ef576105ee61059b565b5b9250929050565b6000806020838503121561060d5761060c6103dd565b5b600083013567ffffffffffffffff81111561062b5761062a6103e2565b5b610637858286016105a0565b92509250509250929050565b7f4576656e746f20696e6578697374656e74650000000000000000000000000000600082015250565b60006106796012836104a5565b915061068482610643565b602082019050919050565b600060208201905081810360008301526106a88161066c565b9050919050565b7f4e487b7100000000000000000000000000000000000000000000000000000000600052602260045260246000fd5b600060028204905060018216806106f657607f821691505b602082108103610709576107086106af565b5b50919050565b7f4e487b7100000000000000000000000000000000000000000000000000000000600052601160045260246000fd5b6000610749826103e7565b9150610754836103e7565b925082820390508181111561076c5761076b61070f565b5b92915050565b7f412064657363726963616f206e616f20706f6465207365722076617a69610000600082015250565b60006107a8601e836104a5565b91506107b382610772565b602082019050919050565b600060208201905081810360008301526107d78161079b565b9050919050565b7f4e487b7100000000000000000000000000000000000000000000000000000000600052604160045260246000fd5b60008190508160005260206000209050919050565b60006020601f8301049050919050565b600082821b905092915050565b60006008830261086f7fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff82610832565b6108798683610832565b95508019841693508086168417925050509392505050565b6000819050919050565b60006108b66108b16108ac846103e7565b610891565b6103e7565b9050919050565b6000819050919050565b6108d08361089b565b6108e46108dc826108bd565b84845461083f565b825550505050565b600090565b6108f96108ec565b6109048184846108c7565b505050565b60005b8281101561092c5761092160008284016108f1565b60018101905061090c565b505050565b601f821115610980578282111561097f5761094b8161080d565b61095483610822565b61095d85610822565b602086101561096b57600090505b80830161097a82840382610909565b505050505b5b505050565b600082821c905092915050565b60006109a360001984600802610985565b1980831691505092915050565b60006109bc8383610992565b9150826002028217905092915050565b6109d58261049a565b67ffffffffffffffff8111156109ee576109ed6107de565b5b6109f882546106de565b610a03828285610931565b600060209050601f831160018114610a365760008415610a24578287015190505b610a2e85826109b0565b865550610a96565b601f198416610a448661080d565b60005b82811015610a6c57848901518255600182019150602085019450602081019050610a47565b86831015610a895784890151610a85601f891682610992565b8355505b6001600288020188555050505b505050505050565b6000610aa9826103e7565b91507fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff8203610adb57610ada61070f565b5b600182019050919050565b82818337600083830152505050565b6000610b0183856104a5565b9350610b0e838584610ae6565b610b17836104e0565b840190509392505050565b6000604082019050610b37600083018661044a565b8181036020830152610b4a818486610af5565b905094935050505056fea2646970667358221220854080cf33671163e5907e14c4714da37aabfd6af0ca87e64f00ecb2e752fdb564736f6c63430008270033";

    private static String librariesLinkedBinary;

    public static final String FUNC_CONSULTAREVENTO = "consultarEvento";

    public static final String FUNC_REGISTRAREVENTO = "registrarEvento";

    public static final String FUNC_TOTALEVENTOS = "totalEventos";

    public static final Event EVENTOREGISTRADO_EVENT = new Event("EventoRegistrado", 
            Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>(true) {}, new TypeReference<Address>(true) {}, new TypeReference<Uint256>() {}, new TypeReference<Utf8String>() {}));
    ;

    @Deprecated
    protected EventoTeste(String contractAddress, Web3j web3j, Credentials credentials,
            BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    protected EventoTeste(String contractAddress, Web3j web3j, Credentials credentials,
            ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, credentials, contractGasProvider);
    }

    @Deprecated
    protected EventoTeste(String contractAddress, Web3j web3j,
            TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    protected EventoTeste(String contractAddress, Web3j web3j,
            TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public static List<EventoRegistradoEventResponse> getEventoRegistradoEvents(
            TransactionReceipt transactionReceipt) {
        List<Contract.EventValuesWithLog> valueList = staticExtractEventParametersWithLog(EVENTOREGISTRADO_EVENT, transactionReceipt);
        ArrayList<EventoRegistradoEventResponse> responses = new ArrayList<EventoRegistradoEventResponse>(valueList.size());
        for (Contract.EventValuesWithLog eventValues : valueList) {
            EventoRegistradoEventResponse typedResponse = new EventoRegistradoEventResponse();
            typedResponse.log = eventValues.getLog();
            typedResponse.id = (BigInteger) eventValues.getIndexedValues().get(0).getValue();
            typedResponse.autor = (String) eventValues.getIndexedValues().get(1).getValue();
            typedResponse.horario = (BigInteger) eventValues.getNonIndexedValues().get(0).getValue();
            typedResponse.descricao = (String) eventValues.getNonIndexedValues().get(1).getValue();
            responses.add(typedResponse);
        }
        return responses;
    }

    public static EventoRegistradoEventResponse getEventoRegistradoEventFromLog(Log log) {
        Contract.EventValuesWithLog eventValues = staticExtractEventParametersWithLog(EVENTOREGISTRADO_EVENT, log);
        EventoRegistradoEventResponse typedResponse = new EventoRegistradoEventResponse();
        typedResponse.log = log;
        typedResponse.id = (BigInteger) eventValues.getIndexedValues().get(0).getValue();
        typedResponse.autor = (String) eventValues.getIndexedValues().get(1).getValue();
        typedResponse.horario = (BigInteger) eventValues.getNonIndexedValues().get(0).getValue();
        typedResponse.descricao = (String) eventValues.getNonIndexedValues().get(1).getValue();
        return typedResponse;
    }

    public Flowable<EventoRegistradoEventResponse> eventoRegistradoEventFlowable(EthFilter filter) {
        return web3j.ethLogFlowable(filter).map(log -> getEventoRegistradoEventFromLog(log));
    }

    public Flowable<EventoRegistradoEventResponse> eventoRegistradoEventFlowable(
            DefaultBlockParameter startBlock, DefaultBlockParameter endBlock) {
        EthFilter filter = new EthFilter(startBlock, endBlock, getContractAddress());
        filter.addSingleTopic(EventEncoder.encode(EVENTOREGISTRADO_EVENT));
        return eventoRegistradoEventFlowable(filter);
    }

    public RemoteFunctionCall<Tuple4<BigInteger, String, BigInteger, String>> consultarEvento(
            BigInteger id) {
        final Function function = new Function(FUNC_CONSULTAREVENTO, 
                Arrays.<Type>asList(new org.web3j.abi.datatypes.generated.Uint256(id)), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}, new TypeReference<Address>() {}, new TypeReference<Uint256>() {}, new TypeReference<Utf8String>() {}));
        return new RemoteFunctionCall<Tuple4<BigInteger, String, BigInteger, String>>(function,
                new Callable<Tuple4<BigInteger, String, BigInteger, String>>() {
                    @Override
                    public Tuple4<BigInteger, String, BigInteger, String> call() throws Exception {
                        List<Type> results = executeCallMultipleValueReturn(function);
                        return new Tuple4<BigInteger, String, BigInteger, String>(
                                (BigInteger) results.get(0).getValue(), 
                                (String) results.get(1).getValue(), 
                                (BigInteger) results.get(2).getValue(), 
                                (String) results.get(3).getValue());
                    }
                });
    }

    public RemoteFunctionCall<TransactionReceipt> registrarEvento(String descricao) {
        final Function function = new Function(
                FUNC_REGISTRAREVENTO, 
                Arrays.<Type>asList(new org.web3j.abi.datatypes.Utf8String(descricao)), 
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<BigInteger> totalEventos() {
        final Function function = new Function(FUNC_TOTALEVENTOS, 
                Arrays.<Type>asList(), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Uint256>() {}));
        return executeRemoteCallSingleValueReturn(function, BigInteger.class);
    }

    @Deprecated
    public static EventoTeste load(String contractAddress, Web3j web3j, Credentials credentials,
            BigInteger gasPrice, BigInteger gasLimit) {
        return new EventoTeste(contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    @Deprecated
    public static EventoTeste load(String contractAddress, Web3j web3j,
            TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        return new EventoTeste(contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    public static EventoTeste load(String contractAddress, Web3j web3j, Credentials credentials,
            ContractGasProvider contractGasProvider) {
        return new EventoTeste(contractAddress, web3j, credentials, contractGasProvider);
    }

    public static EventoTeste load(String contractAddress, Web3j web3j,
            TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        return new EventoTeste(contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public static RemoteCall<EventoTeste> deploy(Web3j web3j, Credentials credentials,
            ContractGasProvider contractGasProvider) {
        return deployRemoteCall(EventoTeste.class, web3j, credentials, contractGasProvider, getDeploymentBinary(), "");
    }

    @Deprecated
    public static RemoteCall<EventoTeste> deploy(Web3j web3j, Credentials credentials,
            BigInteger gasPrice, BigInteger gasLimit) {
        return deployRemoteCall(EventoTeste.class, web3j, credentials, gasPrice, gasLimit, getDeploymentBinary(), "");
    }

    public static RemoteCall<EventoTeste> deploy(Web3j web3j, TransactionManager transactionManager,
            ContractGasProvider contractGasProvider) {
        return deployRemoteCall(EventoTeste.class, web3j, transactionManager, contractGasProvider, getDeploymentBinary(), "");
    }

    @Deprecated
    public static RemoteCall<EventoTeste> deploy(Web3j web3j, TransactionManager transactionManager,
            BigInteger gasPrice, BigInteger gasLimit) {
        return deployRemoteCall(EventoTeste.class, web3j, transactionManager, gasPrice, gasLimit, getDeploymentBinary(), "");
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

    public static class EventoRegistradoEventResponse extends BaseEventResponse {
        public BigInteger id;

        public String autor;

        public BigInteger horario;

        public String descricao;
    }
}
