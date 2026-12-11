import argparse, subprocess, time, json
from teste_vaijunto import rpc, RPC, Client, route, future, log

def docker(*args):
    log('Docker: ' + ' '.join(args))
    subprocess.run(['docker', *args], check=True)
    log('Operacao Docker concluida')
    
def height(u): return int(rpc(u,'eth_blockNumber',[]),16)
def agreement():
    h=hex(min(map(height,RPC))); blocks=[rpc(u,'eth_getBlockByNumber',[h,False]) for u in RPC]
    assert len({b['hash'] for b in blocks})==1, 'Hashes divergentes'
    print('Bloco comum',h,blocks[0]['hash'])
def failure():
    before=height(RPC[0]); docker('stop','vaijunto-node-b')
    try:
        time.sleep(15); after=height(RPC[0]); print('Blocos durante falha:',after-before)
    finally: docker('start','vaijunto-node-b')
    deadline=time.monotonic()+120
    while time.monotonic()<deadline:
        try:
            h=list(map(height,RPC))
            if min(h)>before and max(h)-min(h)<=2: agreement(); return
        except Exception: pass
        time.sleep(3)
    raise AssertionError('Rede nao recuperou no prazo')
def java_failure():
    p=Client('A'); b=Client('B',True); c=Client('C',True); p.credit(100)
    a,z=route('F'); b.publish(a,z,20,future()); i=p.find(a,z); before=p.balance(); h=height(RPC[0]); docker('stop','servidor-b')
    try:
        r=p.reserve(i,a,z); assert r.startswith('ERRO|') and 'PENDENTE' not in r,r
        assert p.balance()==before,'Saldo alterado com empresa indisponivel'
        x,y=route('FC'); c.publish(x,y,30,future()); j=p.find(x,y); from teste_vaijunto import ok; ok(p.reserve(j,x,y)); p.call('FINALIZAR',j); assert p.balance()==before
        assert height(RPC[0])>h,'Blockchain nao avancou'
    finally: docker('start','servidor-b')
def audit(tx):
    receipts=[rpc(u,'eth_getTransactionReceipt',[tx]) for u in RPC]; assert all(receipts),'Recibo ausente'
    assert receipts[0]==receipts[1]==receipts[2],'Recibos divergentes'
    print(json.dumps(receipts[0],indent=2,ensure_ascii=False))
if __name__=='__main__':
    p=argparse.ArgumentParser(); p.add_argument('mode',choices=['consenso','falha-validador','falha-empresa','auditoria']); p.add_argument('--hash'); p.add_argument('--autorizar-parada',action='store_true'); a=p.parse_args()
    if a.mode.startswith('falha') and not a.autorizar_parada: p.error('Use --autorizar-parada em ambiente de teste')
    if a.mode=='consenso': agreement()
    elif a.mode=='falha-validador': failure()
    elif a.mode=='falha-empresa': java_failure()
    else:
        if not a.hash: p.error('Informe --hash')
        audit(a.hash)
