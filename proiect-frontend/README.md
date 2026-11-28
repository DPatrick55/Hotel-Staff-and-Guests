# Frontend hoteluri

Frontend Vue CLI pentru aplicația Spring Boot din `../demo`.

1. Instalează Node.js și npm, apoi pornește MySQL și aplicația `DemoApplication` din IntelliJ. Backendul trebuie să fie disponibil la `http://localhost:8083`.
2. Într-un terminal deschis în `proiect-frontend`, rulează:

   ```powershell
   npm install
   npm run serve
   ```

3. Deschide `http://localhost:8080`. Proxy-ul de dezvoltare trimite cererile `/hotels` către backend.

`npm run build` creează fișierele de producție în `dist`. Proxy-ul din `vue.config.js` funcționează doar în modul de dezvoltare; pentru producție este necesar ca serverul să direcționeze `/hotels` către backend.

Referință pentru configurare: https://cli.vuejs.org/config/#vue-config-js
