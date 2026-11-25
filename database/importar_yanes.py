import argparse
import json
from pathlib import Path
from datetime import datetime
import firebase_admin
from firebase_admin import credentials, firestore

parser = argparse.ArgumentParser(description='Importa os dados iniciais do YANES no Firestore padrão.')
parser.add_argument('credencial', help='Caminho para o JSON privado da conta de serviço')
args = parser.parse_args()
cred = credentials.Certificate(args.credencial)
app = firebase_admin.initialize_app(cred)
db = firestore.client(app)
dados = json.loads(Path(__file__).with_name('yanes_banco.json').read_text(encoding='utf-8'))
campos_data = {'criadoEm', 'atualizadoEm', 'inicio', 'fim', 'dataInicio', 'dataTermino', 'dataHora'}
def converter(valor):
    if isinstance(valor, dict):
        return {k: datetime.fromisoformat(v.replace('Z', '+00:00')) if k in campos_data and isinstance(v, str) else converter(v) for k, v in valor.items()}
    if isinstance(valor, list):
        return [converter(v) for v in valor]
    return valor
print('Projeto:', app.project_id)
if input('Digite o ID do projeto acima para confirmar: ').strip() != app.project_id:
    raise SystemExit('Importação cancelada.')
batch = db.batch()
count = 0
for colecao, documentos in dados.items():
    for id_doc, campos in documentos.items():
        batch.create(db.collection(colecao).document(id_doc), converter(campos))
        count += 1
batch.commit()
print(f'{count} documentos criados em {len(dados)} coleções.')
