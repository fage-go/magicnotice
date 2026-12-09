from pathlib import Path
import argparse
import pycrfsuite, json, gzip, hashlib
cli=argparse.ArgumentParser(description='Export an existing synthetic-data CRFsuite pilot into the MagicNotice Chinese-language assets')
cli.add_argument('pilot_retrain_directory', type=Path)
cli.add_argument('--out', type=Path, default=Path('app/src/zh/assets'))
args=cli.parse_args()
src=args.pilot_retrain_directory
dest=args.out
dest.mkdir(parents=True,exist_ok=True)
for side in ('trigger','action'):
 p=src/'models'/(side+'.crfsuite')
 tag=pycrfsuite.Tagger(); tag.open(str(p)); info=tag.info()
 labels=tag.labels(); idx={x:i for i,x in enumerate(labels)}
 weights={}
 for (f,label),val in sorted(info.state_features.items()):
  weights.setdefault(f,[]).extend([idx[label],val])
 trans=[[0.0]*len(labels) for _ in labels]
 for (a,b),v in info.transitions.items(): trans[idx[a]][idx[b]]=v
 data={'labels':labels,'weights':weights,'transitions':trans,'source_sha256':hashlib.sha256(p.read_bytes()).hexdigest()}
 (dest/('one-line-'+side+'.json.gz')).write_bytes(gzip.compress(json.dumps(data,ensure_ascii=False,separators=(',',':')).encode(),mtime=0))
 print(side,len(labels),(dest/('one-line-'+side+'.json.gz')).stat().st_size)
