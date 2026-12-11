import unittest, socket, os, uuid, time, json, urllib.request, concurrent.futures
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo
from threading import Lock

HOST=os.getenv('VAIJUNTO_HOST','localhost')
PORTS={e:int(os.getenv('PORT_'+e,str(5000+i))) for i,e in enumerate('ABC')}
RPC=[os.getenv('RPC_'+e,'http://localhost:'+str(8545+i)) for i,e in enumerate('ABC')]
RUN=uuid.uuid4().hex[:8]

LOG_LOCK = Lock()

def log(mensagem):
    with LOG_LOCK:
        horario = datetime.now().strftime('%H:%M:%S')
        print(f'[{horario}] {mensagem}', flush=True)

def tcp(e, msg):
    comando = msg.split('|')[0]
    inicio = time.monotonic()

    log(f'[EMP_{e}] Enviando: {comando}')

    try:
        with socket.create_connection(
            (HOST, PORTS[e]), timeout=10
        ) as s:

            s.settimeout(240)
            s.sendall((msg + '\n').encode())

            with s.makefile('r', encoding='utf-8') as f:
                result = f.readline().strip()

        duracao = time.monotonic() - inicio

        if not result:
            raise AssertionError(
                'Servidor encerrou sem resposta: ' + comando
            )

        # Exibe somente o status e o código da resposta.
        # Não imprime tokens, senhas ou dados pessoais.
        partes = result.split('|', 2)
        resposta = '|'.join(partes[:2])

        log(
            f'[EMP_{e}] {comando}: '
            f'{resposta} ({duracao:.2f}s)'
        )

        return result

    except Exception as erro:
        duracao = time.monotonic() - inicio

        log(
            f'[EMP_{e}] FALHA em {comando}: '
            f'{erro} ({duracao:.2f}s)'
        )

        raise

def ok(r):
    if not r.startswith('OK|'): raise AssertionError(r)
    return r.split('|',2)[2] if r.count('|')>=2 else ''

def cpf():
    a=[int(x) for x in str(uuid.uuid4().int)[:9]]
    for n in (10,11):
        d=(sum(x*y for x,y in zip(a,range(n,1,-1)))*10)%11
        a.append(0 if d==10 else d)
    return ''.join(map(str,a))

class Client:
    def __init__(self,e,driver=False):
        self.e=e; self.name='T'+uuid.uuid4().hex[:12]; self.password='Teste1234'; self.gid='EMP_'+e+':'+self.name
        data=f'{self.name};{self.password};{cpf()}'
        if driver: data+=';12345678901&carro&Teste&ABC1234'
        ok(tcp(e,'CONSULTAR|'+self.name)); ok(tcp(e,'REGISTRO|'+data)); self.login()
    def login(self):
        self.token=ok(tcp(self.e,'LOGIN|'+self.name+';'+self.password)).split(';',1)[1]
    def raw(self,cmd,data=None): return tcp(self.e,cmd+'|'+self.name+';'+self.token+('|' + data if data is not None else ''))
    def call(self,cmd,data=None): return ok(self.raw(cmd,data))

    def balance(self):
        saldo = tuple(
            map(int, self.call('CONSULTAR_SALDO').split(';'))
        )

        log(
            f'[{self.gid}] SALDO | '
            f'Disponivel: {saldo[0]} | '
            f'Comprometido: {saldo[1]} | '
            f'Total: {saldo[2]}'
        )

        return saldo
        
    def credit(self,n): self.call('ADICIONAR_CREDITOS',str(n))
    def publish(self,a,b,n,when,seats=1):
        self.call('MOTORISTA'); self.call('PUBLICAR',f'{a};{b};{when:%d&%m&%Y&%H:%M};{seats};{n};{a}&{b}')
    def find(self,a,b,kind='DIRETA',wait=40):
        end=time.monotonic()+wait
        while True:
            r=self.raw('BUSCAR',a+';'+b)
            if r.startswith('OK|'):
                for item in ok(r).split('~'):
                    fields=item.split(';')
                    if fields[0]==kind: return fields[1]
            if time.monotonic()>=end: raise AssertionError('Busca: '+r)
            time.sleep(2)
    def reserve(self,id,a,b): return self.raw('RESERVAR',id+';'+a+';'+b)


def rpc(url,method,params):
    req=urllib.request.Request(url,json.dumps(dict(jsonrpc='2.0',id=1,method=method,params=params)).encode(),{'Content-Type':'application/json'})
    with urllib.request.urlopen(req,timeout=10) as f: r=json.load(f)
    if 'error' in r: raise AssertionError(r['error'])
    return r['result']

def future(hours=72): return datetime.now(ZoneInfo('America/Sao_Paulo'))+timedelta(hours=hours)
def route(tag): return ('Origem'+RUN+tag,'Destino'+RUN+tag)

class Tests(unittest.TestCase):
    def setUp(self):
        self.inicio = time.monotonic()

        print('\n' + '=' * 65, flush=True)
        log(f'INICIANDO TESTE: {self._testMethodName}')
        print('=' * 65, flush=True)

    def tearDown(self):
        duracao = time.monotonic() - self.inicio

        print('-' * 65, flush=True)
        log(
            f'FIM DO TESTE: {self._testMethodName} '
            f'({duracao:.2f}s)'
        )
        print('=' * 65, flush=True)

    def test_double_spend(self):
        p=Client('A'); b=Client('B',True); c=Client('C',True); p.credit(100)
        a,z=route('D1'); x,y=route('D2'); b.publish(a,z,70,future()); c.publish(x,y,70,future())
        i=p.find(a,z); j=p.find(x,y)
        with concurrent.futures.ThreadPoolExecutor(2) as ex:
            fs=[ex.submit(p.reserve,i,a,z),ex.submit(p.reserve,j,x,y)]; results=[f.result() for f in fs]
        self.assertEqual(sum(r.startswith('OK|') for r in results),1,results)
        self.assertEqual(p.balance(),(30,70,100)); self.assertTrue(any(r.startswith('ERRO|') and 'PENDENTE' not in r for r in results),results)
        # The failed route must still be available.
        if results[0].startswith('OK|'): self.assertEqual(p.find(x,y),j); p.call('FINALIZAR',i)
        else: self.assertEqual(p.find(a,z),i); p.call('FINALIZAR',j)
        self.assertEqual(p.balance(),(100,0,100))
    def test_late_cancel(self):
        p=Client('A'); b=Client('B',True); p.credit(100); a,z=route('L'); b.publish(a,z,20,future(12)); i=p.find(a,z)
        ok(p.reserve(i,a,z)); self.assertEqual(p.balance(),(80,20,100)); p.call('FINALIZAR',i)
        self.assertEqual(p.balance(),(96,0,96)); self.assertEqual(p.find(a,z),i)
    def test_composite_payment(self):
        p = Client('A')
        b = Client('B', True)
        c = Client('C', True)

        p.credit(100)

        a, z = route('P')
        m = 'Meio' + RUN
        t = future()

        b.publish(a, m, 20, t)
        c.publish(m, z, 30, t + timedelta(hours=2))

        i = p.find(a, m)
        j = p.find(m, z)
        comp = p.find(a, z, 'COMPOSTA')

        before_b = b.balance()[0]
        before_c = c.balance()[0]

        # Reserva composta.
        p.call('RESERVAR_COMPOSTA', comp)

        self.assertEqual(p.balance(), (50, 50, 100))
        self.assertIn(comp, p.call('HISTORICO'))

        # Passageiro não pode iniciar a corrida.
        self.assertTrue(
            p.raw('INICIAR', i).startswith('ERRO|')
        )

        # Primeiro motorista conclui seu trecho.
        b.call('INICIAR', i)
        b.call('CONCLUIR', i)

        # Nenhum pagamento deve ser liberado ainda.
        self.assertEqual(p.balance(), (50, 50, 100))
        self.assertEqual(b.balance()[0], before_b)
        self.assertEqual(c.balance()[0], before_c)

        # Segundo motorista conclui seu trecho.
        c.call('INICIAR', j)
        c.call('CONCLUIR', j)

        # Todos os pagamentos são liberados conjuntamente.
        self.assertEqual(p.balance(), (50, 0, 50))
        self.assertEqual(b.balance()[0], before_b + 20)
        self.assertEqual(c.balance()[0], before_c + 30)

        # Repetir a conclusão não deve duplicar pagamentos.
        c.raw('CONCLUIR', j)

        self.assertEqual(p.balance(), (50, 0, 50))
        self.assertEqual(b.balance()[0], before_b + 20)
        self.assertEqual(c.balance()[0], before_c + 30)
    def test_identity(self):
        p=Client('A'); q=Client('A'); p.credit(20); before=p.balance()
        for cmd,data in [('CONSULTAR_SALDO',None),('ADICIONAR_CREDITOS','100'),('RESERVAR','EMP_B:CAR001;X;Y')]:
            msg=cmd+'|'+p.name+';'+q.token+('|' + data if data else '')
            self.assertTrue(tcp('A',msg).startswith('ERRO|'),cmd)
        self.assertEqual(p.balance(),before)
    def test_reputation(self):
        p=Client('A'); b=Client('B',True); outsider=Client('C'); p.credit(20); a,z=route('R'); b.publish(a,z,20,future()); i=p.find(a,z); ok(p.reserve(i,a,z))
        b.call('INICIAR',i); b.call('CONCLUIR',i)
        p.call('AVALIAR',i+';'+b.gid+';5;Teste integrado')
        self.assertTrue(p.raw('AVALIAR',i+';'+b.gid+';5;Duplicada').startswith('ERRO|'))
        self.assertTrue(outsider.raw('AVALIAR',i+';'+b.gid+';1;Sem participar').startswith('ERRO|'))
        print('Avaliacao:',p.call('CONSULTAR_AVALIACAO',i+';'+p.gid+';'+b.gid))
        print('Reputacao:',p.call('CONSULTAR_REPUTACAO',b.gid))
        b.call('CONTESTAR_AVALIACAO',i+';'+p.gid+';Contestacao de teste')
        print('Contestacao:',b.call('CONSULTAR_CONTESTACAO',i+';'+p.gid+';'+b.gid))
    def test_ledger_agreement(self):
        heights=[int(rpc(u,'eth_blockNumber',[]),16) for u in RPC]; h=hex(min(heights)); blocks=[rpc(u,'eth_getBlockByNumber',[h,False]) for u in RPC]
        for key in ('hash','stateRoot','transactionsRoot','receiptsRoot'): self.assertEqual(len({b[key] for b in blocks}),1,key)
        print('Bloco comum:',h,blocks[0]['hash'])

if __name__=='__main__': unittest.main(verbosity=2)
