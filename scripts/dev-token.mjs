import {createHmac} from 'node:crypto';
const args=process.argv.slice(2);const value=(flag,fallback)=>{const i=args.indexOf(flag);return i>=0?args[i+1]:fallback};
const secret=process.env.JWT_SECRET??'development-secret-key-change-this-to-32-bytes-minimum';
if(Buffer.byteLength(secret)<32)throw new Error('JWT_SECRET must contain at least 32 bytes');
const now=Math.floor(Date.now()/1000);const header=Buffer.from(JSON.stringify({alg:'HS256',typ:'JWT'})).toString('base64url');
const payload=Buffer.from(JSON.stringify({iss:process.env.JWT_ISSUER??'smartqueue',aud:process.env.JWT_AUDIENCE??'smartqueue-api',sub:value('--subject','local-user'),roles:[value('--role','USER')],iat:now,exp:now+3600})).toString('base64url');
const data=`${header}.${payload}`;console.log(`${data}.${createHmac('sha256',secret).update(data).digest('base64url')}`);
