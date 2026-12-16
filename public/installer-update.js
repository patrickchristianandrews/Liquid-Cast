// Only update an already installed worker; never install the retired web player for new visitors.
if('serviceWorker' in navigator){navigator.serviceWorker.getRegistration().then(r=>{if(r)r.update().catch(()=>{})}).catch(()=>{})}
