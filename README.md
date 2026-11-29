# Hotel Staff and Guests

Proiect realizat pentru disciplina Sisteme de Control Distribuit.

## Descriere

Sistem distribuit pentru administrarea activitatilor unui hotel,
gestionarea rezervarilor, coordonarea personalului si furnizarea
serviciilor pentru clienti.

Aplicatia utilizeaza un backend centralizat, doua interfete web,
o aplicatie mobila si un serviciu extern de inteligenta artificiala.

## Tehnologii

| Componenta | Tehnologie |
|---|---|
| Backend | Java 27, Spring Boot 4.1.1 |
| Persistenta | Spring Data JPA, Hibernate, JdbcTemplate |
| Baza de date | MySQL 8 |
| Migrari | Flyway |
| Securitate | Spring Security, RBAC, CSRF |
| Frontend | Vue.js, HTML, CSS, JavaScript |
| Mobile | React Native, Expo |
| Comunicare | REST API, Server-Sent Events |
| Inteligenta artificiala | Google Gemini |
| Build si testare | Maven, JUnit |
| Versionare | Git, GitHub |

## Arhitectura

Sistemul utilizeaza o arhitectura client-server,
organizata sub forma unui monolit modular.

- Dashboard web pentru administrator si receptie.
- Portal web pentru clienti.
- Aplicatie mobila pentru angajati.
- Backend comun Spring Boot.
- Baza de date relationala MySQL.
- Integrare Gemini exclusiv prin backend.

Clientii comunica prin REST API si, pentru personal,
primesc notificari active prin SSE.

## Roluri

| Rol | Responsabilitati |
|---|---|
| ADMIN | Administrare hotel, resurse, personal si conturi |
| RECEPTIONIST | Rezervari, cazare, sarcini si servicii |
| STAFF | Sarcini proprii si notificari |
| GUEST | Rezervari si servicii pentru clienti |

## Functionalitati

### Administrarea hotelului

- Administrare camere si tipuri de camere.
- Administrare angajati, clienti si conturi.
- Verificarea disponibilitatii camerelor.
- Crearea, modificarea si anularea rezervarilor.
- Tarifare dinamica pentru adulti si copii.
- Check-in si check-out.
- Rapoarte de ocupare.
- Crearea si repartizarea sarcinilor.
- Generarea automata a sarcinilor de curatenie.

### Portalul clientilor

- Inregistrare si autentificare.
- Consultarea informatiilor despre hotel.
- Rezervarea camerelor si consultarea istoricului.
- Rezervarea locurilor de parcare.
- Comenzi la restaurant.
- Solicitarea serviciilor hoteliere.
- Publicarea recenziilor dupa sejur.
- Concierge AI.

### Aplicatia mobila

- Autentificarea angajatilor.
- Consultarea si filtrarea sarcinilor proprii.
- Actualizarea starii sarcinilor.
- Notificari active prin SSE.
- Marcarea notificarilor drept citite.
- Consultarea ultimei liste incarcate la pierderea conexiunii.

### Inteligenta artificiala

Gemini transforma cererile personalului in sugestii
structurate de sarcini, validate de backend.

Crearea sarcinii necesita confirmarea utilizatorului.

Concierge AI furnizeaza raspunsuri informative clientilor,
fara executarea automata a rezervarilor sau comenzilor.

## Baza de date

Schema contine 17 tabele de aplicatie si 28 de chei externe.

- hotels
- room_types
- rooms
- guests
- employees
- user_accounts
- reservations
- reservation_guests
- tasks
- notifications
- ai_interactions
- parking_spaces
- parking_bookings
- restaurant_products
- restaurant_orders
- restaurant_order_items
- hotel_reviews

Schema existenta este gestionata prin Flyway,
cu baseline V1 si migrarile V2-V7.

## Structura proiectului

- demo/ - backend Spring Boot
- demo/src/main/java/ - cod Java
- demo/src/main/resources/static/ - interfete web
- demo/src/main/resources/db/migration/ - migrari SQL
- demo/src/test/ - teste automate
- hotel-mobile/ - aplicatie React Native / Expo

## Cerinte pentru rulare

- JDK 27, conform configuratiei de compilare.
- MySQL Server 8.
- IntelliJ IDEA sau un IDE compatibil.
- Maven Wrapper inclus in proiect.
- Node.js si Expo pentru rularea aplicatiei mobile.
- Cheie Gemini API pentru functionalitatile AI.

## Pornirea backendului

Configurati baza MySQL hotel_staff_guests si
credentialele DB_USERNAME si DB_PASSWORD.

Pentru instalarea pe o baza complet noua este necesara
initializarea schemei de baza compatibile cu baseline V1.

Configurati GEMINI_API_KEY pentru serviciile AI.

Porniti DemoApplication din IntelliJ IDEA
sau utilizati Maven Wrapper din directorul demo:

    .\mvnw.cmd spring-boot:run

Backendul ruleaza pe portul 8083 in configuratia proiectului.

## Acces web

- Autentificare: http://localhost:8083/login.html
- Dashboard: http://localhost:8083/dashboard.html
- Portal clienti: http://localhost:8083/guest.html

## Pornirea aplicatiei mobile

Telefonul si calculatorul trebuie sa fie conectate
la aceeasi retea locala.

Din directorul hotel-mobile, instalati dependentele:

    npm install

Configurati adresa API utilizand IP-ul calculatorului:

    $env:EXPO_PUBLIC_API_URL = "http://IP_PC:8083/api/v1"

Porniti Expo:

    .\node_modules\.bin\expo.cmd start --go --lan --port 8081

Scanati codul QR utilizand Expo Go si autentificati-va
cu un cont STAFF.

## Securitate si consistenta

- Autorizare pe roluri si proprietatea resurselor.
- Parole stocate sub forma de hash.
- Protectie CSRF.
- Tranzactii pentru operatiile de business.
- Controlul concurentei prin versiuni si blocari.
- Verificarea suprapunerii rezervarilor.
- Notificari persistente si publicare dupa commit.
- Validarea rezultatelor AI pe server.

Credentialele si cheile API nu se publica in repository.

## Testare

Ultima rulare completa: 29 noiembrie 2026.

| Indicator | Rezultat |
|---|---:|
| Teste executate | 94 |
| Teste trecute | 94 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |

Rezultat Maven: BUILD SUCCESS.

Testele utilizeaza profilul t01 si baza separata
hotel_staff_guests_t01, cu bootstrap dezactivat.

Suita automata existenta a trecut integral.
Validarea manuala completa a modulelor noi este distincta.

## Limite

Aplicatia nu proceseaza plati online.
Valorile rezervarilor si comenzilor sunt informative.
Aplicatia mobila nu implementeaza notificari push in fundal
sau sincronizare offline completa.

## Scop academic

Proiect dezvoltat pentru demonstrarea comunicarii distribuite,
persistentei relationale, tranzactiilor, securitatii,
notificarilor active si integrarii inteligentei artificiale.