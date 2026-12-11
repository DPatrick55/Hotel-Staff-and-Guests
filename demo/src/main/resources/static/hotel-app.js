/* Hotel Staff & Guests - frontend Vue 3. API: Spring Boot, aceeasi origine, cookie + CSRF. */
(function (global) {
'use strict';
const API='/api/v1';
const todayInHotel=()=>new Intl.DateTimeFormat('sv-SE',{timeZone:'Europe/Bucharest',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());
const TITLES={dashboard:'Dashboard',roomTypes:'Tipuri camere',rooms:'Camere',guests:'Oaspeți',employees:'Angajați',accounts:'Conturi',reservations:'Rezervări',tasks:'Sarcini',notifications:'Notificări',reports:'Raport ocupare',settings:'Setări hotel',ai:'Asistent Gemini',guestPreview:'Portal clienți'};
const DESCRIPTIONS={roomTypes:'Capacitate, tarife și tipuri disponibile',rooms:'Numerele camerelor și starea operațională',guests:'Oaspeți activi și istoricul datelor de contact',employees:'Personal și departamente',reservations:'Rezervări, schimbări de sejur, check-in / check-out',tasks:'Sarcini, atribuire și urmărirea progresului'};
const MENU=[
{id:'dashboard',title:'Dashboard',icon:'▦',group:'Principal',roles:['ADMIN','RECEPTIONIST','STAFF'],description:'Activitatea zilei și acces rapid'},
{id:'reservations',title:'Rezervări',icon:'▣',group:'Operațiuni',roles:['ADMIN','RECEPTIONIST'],description:'Rezervare, modificare, anulare și cazare'},
{id:'tasks',title:'Sarcini',icon:'☑',group:'Operațiuni',roles:['ADMIN','RECEPTIONIST','STAFF'],description:'Planificare, atribuire și schimbare status'},
{id:'notifications',title:'Notificări',icon:'♧',group:'Operațiuni',roles:['ADMIN','RECEPTIONIST','STAFF'],description:'Notificări personale și actualizări SSE'},
{id:'roomTypes',title:'Tipuri camere',icon:'◈',group:'Resurse',roles:['ADMIN','RECEPTIONIST'],description:'Capacitate și tarife de bază'},
{id:'rooms',title:'Camere',icon:'▤',group:'Resurse',roles:['ADMIN','RECEPTIONIST'],description:'Camere active, mentenanță și curățenie'},
{id:'guests',title:'Oaspeți',icon:'◉',group:'Resurse',roles:['ADMIN','RECEPTIONIST'],description:'Datele oaspeților și activare'},
{id:'employees',title:'Angajați',icon:'♙',group:'Administrare',roles:['ADMIN','RECEPTIONIST'],description:'Personal și departamente'},
{id:'accounts',title:'Conturi',icon:'⚿',group:'Administrare',roles:['ADMIN'],description:'Conturi și drepturi de acces'},
{id:'reports',title:'Raport ocupare',icon:'▥',group:'Analiză',roles:['ADMIN','RECEPTIONIST'],description:'Procentul de ocupare al hotelului'},
{id:'settings',title:'Setări hotel',icon:'⚙',group:'Administrare',roles:['ADMIN','RECEPTIONIST'],description:'Datele hotelului unic'},
{id:'ai',title:'Asistent Gemini',icon:'✧',group:'Analiză',roles:['ADMIN','RECEPTIONIST'],description:'Generează sugestii de sarcini și confirmă-le manual'},
{id:'guestPreview',title:'Portal clienți',icon:'◇',group:'Experiența oaspeților',roles:['ADMIN','RECEPTIONIST'],description:'Previzualizare catalog și simulatoare pentru clienți'}
];
const COLUMNS={
roomTypes:[['id','ID'],['name','Tip'],['capacity','Capacitate'],['baseRate','Tarif/noapte']],
rooms:[['id','ID'],['number','Număr'],['floor','Etaj'],['roomTypeId','ID tip'],['operationalStatus','Stare'],['cleaningStatus','Curățenie'],['version','Versiune']],
guests:[['id','ID'],['firstName','Prenume'],['lastName','Nume'],['email','E-mail'],['phone','Telefon'],['active','Activ']],
employees:[['id','ID'],['firstName','Prenume'],['lastName','Nume'],['department','Departament'],['email','E-mail'],['phone','Telefon'],['active','Activ']],
reservations:[['id','ID'],['roomId','Cameră'],['checkIn','Sosire'],['checkOut','Plecare'],['guestCount','Oaspeți'],['status','Status'],['totalAmount','Total'],['version','Versiune']],
tasks:[['id','ID'],['title','Sarcină'],['roomId','Cameră'],['type','Tip'],['priority','Prioritate'],['status','Status'],['assignedToId','Responsabil'],['version','Versiune']]
};
const ENUMS={
operationalStatus:['ACTIVE','MAINTENANCE','RETIRED'],
roomStatus:['ACTIVE','MAINTENANCE','RETIRED'],
priority:['LOW','NORMAL','HIGH'],
type:['CLEANING','MAINTENANCE','GUEST_SERVICE'],
department:['FRONT_DESK','HOUSEKEEPING','MAINTENANCE','GUEST_SERVICES','MANAGEMENT'],
role:['ADMIN','RECEPTIONIST','STAFF']
};
const LAB={
ACTIVE:'Activ',INACTIVE:'Inactiv',MAINTENANCE:'Mentenanță',RETIRED:'Retrasă',CLEAN:'Curată',DIRTY:'Murdară',CLEANING:'În curățenie',
CONFIRMED:'Confirmată',CHECKED_IN:'Cazat',CHECKED_OUT:'Plecat',CANCELLED:'Anulată',OPEN:'Deschisă',IN_PROGRESS:'În lucru',DONE:'Finalizată',
LOW:'Scăzută',NORMAL:'Normală',HIGH:'Ridicată',GUEST_SERVICE:'Servicii oaspeți',HOUSEKEEPING:'Curățenie',FRONT_DESK:'Recepție',GUEST_SERVICES:'Servicii oaspeți',MANAGEMENT:'Conducere',
ADMIN:'Administrator',RECEPTIONIST:'Recepționer',STAFF:'Personal',
id:'Identificator',guestIds:'ID oaspeți',primaryGuestId:'ID titular',roomId:'ID cameră',assignedToId:'ID angajat responsabil',
sourceReservationId:'ID rezervare sursă',createdById:'ID cont creator',createdAt:'Creat la',updatedAt:'Actualizat la',dueAt:'Termen',completedAt:'Finalizat la',version:'Versiune',
checkIn:'Sosire',checkOut:'Plecare',nightlyRate:'Tarif/noapte',totalAmount:'Valoare totală',guestCount:'Număr oaspeți'
};
const f=(key,title,type='text',required=false,extra={})=>({key,title,type,required,...extra});
const FORM_FIELDS={
roomTypes:[f('name','Denumire','text',true,{maxlength:100}),f('capacity','Capacitate (persoane)','number',true,{min:1}),f('baseRate','Tarif pe noapte (RON)','number',true,{min:0,step:'0.01'})],
rooms:[f('roomTypeId','Tip de cameră','select',true,{source:'roomTypes'}),f('number','Număr cameră','text',true,{maxlength:15}),f('floor','Etaj','number',true),f('operationalStatus','Stare operațională','select',true,{source:'operationalStatus'})],
guests:[f('firstName','Prenume','text',true,{maxlength:100}),f('lastName','Nume','text',true,{maxlength:100}),f('email','E-mail','email',false),f('phone','Telefon','tel',true,{maxlength:30})],
employees:[f('firstName','Prenume','text',true),f('lastName','Nume','text',true),f('email','E-mail','email',true),f('phone','Telefon','tel',true,{maxlength:30}),f('department','Departament','select',true,{source:'department'})],
tasks:[f('roomId','Cameră','select',true,{source:'rooms'}),f('title','Titlu','text',true,{wide:true}),f('description','Descriere','textarea',true,{wide:true}),f('type','Tip sarcină','select',true,{source:'type'}),f('department','Departament','select',true,{source:'department'}),f('priority','Prioritate','select',true,{source:'priority'}),f('dueAt','Termen limită','datetime-local',true),f('assignedToId','Responsabil (opțional)','select',false,{source:'employees'})]
};
const PATHS={roomTypes:'/room-types',rooms:'/rooms',guests:'/guests',employees:'/employees',reservations:'/reservations',tasks:'/tasks'};
function normalList(data){if(Array.isArray(data))return {items:data,total:data.length};return {items:Array.isArray(data?.items)?data.items:[],total:Number(data?.total||0)};}
async function loadAllPages(path){
 const items=[];
 for(let page=0;;page++){
  const result=normalList(await request(path+'?page='+page+'&size=100'));
  items.push(...result.items);
  if(!result.items.length||items.length>=result.total)return items;
 }
}
function messageFromResponse(body,status){if(body&&typeof body==='object'){
 if(typeof body.message==='string'&&body.message.trim())return body.message;
 if(typeof body.detail==='string')return body.detail;
 if(body.fieldErrors&&typeof body.fieldErrors==='object')return Object.entries(body.fieldErrors).map(([k,v])=>k+': '+v).join('; ')||('Eroare HTTP '+status);
}return 'Cererea a eșuat (HTTP '+status+').';}
let csrfCached=null;
async function request(path,method='GET',payload){
 const headers={'Accept':'application/json'};
 if(payload!==undefined)headers['Content-Type']='application/json';
 if(method!=='GET'&&method!=='HEAD'){
  const t=await fetch(API+'/auth/csrf',{credentials:'same-origin',cache:'no-store'});
  if(!t.ok)throw Error('Nu s-a putut obține tokenul CSRF ('+t.status+').');
  csrfCached=await t.json();headers[csrfCached.headerName||'X-CSRF-TOKEN']=csrfCached.token;
 }
 let res;
 try{res=await fetch((path.startsWith('/api/')||path.startsWith('/hotels')? '':API)+path,{method,headers,credentials:'same-origin',cache:'no-store',body:payload===undefined?undefined:JSON.stringify(payload)});}
 catch{throw Error('Conexiunea cu serverul a fost întreruptă. Verifică DemoApplication.');}
 if(res.status===401){window.location.replace('/login.html');throw Error('Sesiunea a expirat. Autentifică-te din nou.');}
 let data=null;const raw=await res.text();if(raw){try{data=JSON.parse(raw);}catch{data=raw;}}
 if(!res.ok){const err=new Error(messageFromResponse(data,res.status));err.status=res.status;throw err;}
 return data;
}
function safeId(x){const n=Number(x);return Number.isInteger(n)&&n>0?n:null;}
function numberOrNull(x){return x===null||x===undefined||x===''?null:Number(x);}
function toInstant(x){if(!x)return null;const d=new Date(x);if(Number.isNaN(d.getTime()))throw Error('Termenul limită este invalid.');return d.toISOString();}
function asLocalDatetime(x){if(!x)return '';const d=new Date(x);const two=n=>String(n).padStart(2,'0');return d.getFullYear()+'-'+two(d.getMonth()+1)+'-'+two(d.getDate())+'T'+two(d.getHours())+':'+two(d.getMinutes());}

// v8 - Date demonstrative, nu oferte sau inventar real.
const GP_DISHES = [
 {id:'breakfast',category:'Mic dejun',name:'Mic dejun continental',desc:'Ouă, croissant, fructe și cafea',price:45,allergens:'Ouă, gluten, lapte'},
 {id:'omelette',category:'Mic dejun',name:'Omletă cu legume',desc:'Ouă, ardei, verdeață și pâine',price:29,allergens:'Ouă, gluten'},
 {id:'soup',category:'Feluri principale',name:'Supă cremă de legume',desc:'Legume de sezon, crutoane',price:26,allergens:'Gluten, țelină'},
 {id:'chicken',category:'Feluri principale',name:'Pui la grătar',desc:'Cartofi copți și legume',price:48,allergens:'De verificat la bucătărie'},
 {id:'pasta',category:'Feluri principale',name:'Paste carbonara',desc:'Ou, parmezan, guanciale',price:42,allergens:'Gluten, ouă, lapte'},
 {id:'cake',category:'Deserturi',name:'Tiramisu',desc:'Cremă de mascarpone și cacao',price:25,allergens:'Gluten, ouă, lapte'},
 {id:'water',category:'Băuturi',name:'Apă minerală',desc:'500 ml',price:9,allergens:'—'},
 {id:'coffee',category:'Băuturi',name:'Cappuccino',desc:'Cafea și lapte',price:14,allergens:'Lapte'}
];
const GP_FACILITIES=[['Wi-Fi','Conexiune în camere'],['Recepție 24/7','Asistență pe durata sejurului'],['Restaurant','Mic dejun și cină'],['Parcare','Locuri numerotate'],['Room service','Servicii la cameră'],['Piscină și SPA','Relaxare și wellness'],['Fitness','Zonă de antrenament'],['Accesibilitate','Facilități de confirmat']];
const GP_PLACES=[['Piața Unirii','Centru istoric'],['Cetatea Oradea','Patrimoniu'],['Aquapark Nymphaea','Agrement'],['Băile Felix','Relaxare balneară'],['Gara Oradea','Transport'],['Aeroportul Oradea','Transport']];
const GP_PHOTOS=[
 {name:'Cameră dublă',credit:'Shixart1985 · CC BY 2.0',source:'https://commons.wikimedia.org/wiki/File:Modern_double_bed_in_a_decorated_hotel_room.jpg',license:'https://creativecommons.org/licenses/by/2.0/',url:'https://thumb.wikimedia.org/wikipedia/commons/thumb/6/65/Modern_double_bed_in_a_decorated_hotel_room.jpg/960px-Modern_double_bed_in_a_decorated_hotel_room.jpg',kind:'room'},
 {name:'Cameră cu vedere',credit:'JesusisGreat7 · CC0',source:'https://commons.wikimedia.org/wiki/File:Hotel_room_with_traditional_wooden_decor_and_city_view.jpg',license:'https://creativecommons.org/publicdomain/zero/1.0/',url:'https://upload.wikimedia.org/wikipedia/commons/c/c4/Hotel_room_with_traditional_wooden_decor_and_city_view.jpg',kind:'room'},
 {name:'Restaurant',credit:'Shiftchange · CC0',source:'https://commons.wikimedia.org/wiki/File:Front_dining_room_Rosevale_Retreat_Hotel.jpg',license:'https://creativecommons.org/publicdomain/zero/1.0/',url:'https://thumb.wikimedia.org/wikipedia/commons/thumb/4/4f/Front_dining_room_Rosevale_Retreat_Hotel.jpg/960px-Front_dining_room_Rosevale_Retreat_Hotel.jpg',kind:'dining'}
];
const GP_TABS=[['overview','Hotel'],['stay','Cazare și tarife'],['parking','Parcare'],['dining','Restaurant'],['kitchen','Bucătărie demo'],['explore','Împrejurimi și recenzii'],['summary','Rezumat']];
function gpAddDays(date,n){const d=new Date(date+'T00:00:00Z');d.setUTCDate(d.getUTCDate()+n);return d.toISOString().slice(0,10);}
function gpNights(a,b){if(!/^\d{4}-\d{2}-\d{2}$/.test(a||'')||!/^\d{4}-\d{2}-\d{2}$/.test(b||''))return 0;const start=Date.parse(a+'T00:00:00Z'),end=Date.parse(b+'T00:00:00Z');if(!Number.isFinite(start)||!Number.isFinite(end))return 0;return Math.round((end-start)/86400000);}

function createHotelApp(){return {
 data(){return {
  ready:false,me:{username:'',role:'STAFF',employeeId:null},view:'dashboard',busy:false,error:'',lastErrorStatus:0,message:'',toast:'',sse:null,sseConnected:false,sseCleanup:null,sseEpoch:0,unreadCount:0,
  items:[],total:0,page:0,pageSize:20,filterText:'',filterStatus:'',filterFrom:'',filterTo:'',filterGuestId:'',detail:null,modal:null,editingId:null,formResource:'',form:{},returnToWizard:false,
  listLoading:false,listError:'',listRevision:0,viewRevision:0,listFilters:'',
  filterRoomTypeId:'',filterPriority:'',
  lookup:{roomTypes:[],rooms:[],guests:[],employees:[]},
  accountEmployeesLoaded:false,accountEmployeesError:'',
  dashboardStats:{rooms:'—',reservations:'—',tasks:'—'},
  today:todayInHotel(),reportDate:todayInHotel(),report:null,hotelId:1,hotel:null,hotelForm:{},
  onlyUnread:false,notificationPage:0,notificationTotal:0,notifications:[],
  accounts:[],accountsLoaded:false,accountCreate:{employeeId:'',username:'',password:'',role:'STAFF'},accountUpdate:{id:'',role:'STAFF',active:true},
  aiRooms:[],aiRoomsLoaded:false,aiLoadingRooms:false,aiBusy:false,aiError:'',aiForm:{roomId:'',inputText:''},aiResult:null,aiSuggestion:null,aiDueAt:'',aiTaskId:null,
  guestActivity:null,
guestActivityLoading:false,
guestActivityError:'',
guestActivityTab:'requests',
gpTab:'overview',gpHotel:null,gpTypes:[],gpCatalogBusy:false,gpCatalogErrors:[],gpStars:4,gpFacilities:GP_FACILITIES,gpPlaces:GP_PLACES,gpPhotos:GP_PHOTOS,gpPhotoErrors:{},gpTabs:GP_TABS,gpLoadPhotos:true,
  gpStay:{checkIn:todayInHotel(),checkOut:gpAddDays(todayInHotel(),4),adults:2,children:0,ages:[]},gpAvail:[],gpAvailKey:'',gpAvailBusy:false,gpAvailError:'',gpAvailSeq:0,
  gpSpots:Array.from({length:20},(_,i)=>({id:i+1,code:'P'+String(i+1).padStart(2,'0'),kind:[19,20].includes(i+1)?'EV':[1,2].includes(i+1)?'Accesibil':'Standard',occupied:[2,4,8,12,16,19].includes(i+1)})),gpParking:null,
  gpDishes:GP_DISHES,gpCategory:'Toate',gpCart:{},gpDelivery:'room',gpServices:[],gpOrders:[],gpOrderCounter:0,
  actionValue:'',reservationEditId:null,reservationVersion:null,reservationOriginal:null,
  wizard:{step:1,checkIn:todayInHotel(),checkOut:'',guestCount:1,adultCount:1,childCount:0,childAges:[],available:[],roomId:'',guestIds:[],adultGuestIds:[],childGuestIds:[],newChildIndex:null,primaryGuestId:''}
 };},
 computed:{
  gpNightCount(){return gpNights(this.gpStay.checkIn,this.gpStay.checkOut);},
  gpStayError(){const s=this.gpStay;if(!s.checkIn||s.checkIn<this.today)return 'Sosirea trebuie să fie astăzi sau ulterior.';if(this.gpNightCount<1||this.gpNightCount>365)return 'Alege un sejur între 1 și 365 de nopți.';if(!Number.isInteger(s.adults)||s.adults<1||s.adults>6||!Number.isInteger(s.children)||s.children<0||s.children>5||s.adults+s.children>10)return 'Alege între 1 și 10 oaspeți, dintre care cel puțin un adult.';if(s.ages.length!==s.children||s.ages.some(a=>a===''||a===null||!Number.isInteger(Number(a))||Number(a)<0||Number(a)>17))return 'Completează vârsta fiecărui copil (0–17 ani).';return '';},
  gpRate(){return this.gpNightCount>=4?235:275;},
  gpBaseTotal(){return this.gpStayError?0:this.gpNightCount*this.gpRate;},
  gpSavings(){return this.gpStayError?0:this.gpNightCount*(275-this.gpRate);},
  gpChildTotal(){if(this.gpStayError)return 0;return this.gpStay.ages.reduce((sum,a)=>sum+(Number(a)<=5?0:Number(a)<=11?25:37.5),0)*this.gpNightCount;},
  gpCurrentKey(){const s=this.gpStay;return JSON.stringify([s.checkIn,s.checkOut,s.adults,s.children,s.ages]);},
  gpShownAvailability(){return this.gpAvailKey===this.gpCurrentKey&&!this.gpStayError;},
  gpParkingTotal(){return this.gpStayError||!this.gpParking?0:this.gpNightCount*25;},
  gpCategories(){return ['Toate',...new Set(this.gpDishes.map(d=>d.category))];},
  gpFilteredDishes(){return this.gpCategory==='Toate'?this.gpDishes:this.gpDishes.filter(d=>d.category===this.gpCategory);},
  gpCartLines(){return this.gpDishes.filter(d=>Number(this.gpCart[d.id])>0).map(d=>({...d,qty:this.gpCart[d.id],total:d.price*this.gpCart[d.id]}));},
  gpFoodTotal(){return this.gpCartLines.reduce((sum,d)=>sum+d.total,0);},
  gpOrderedTotal(){return this.gpOrders.filter(o=>o.status!=='CANCELLED').reduce((sum,o)=>sum+o.total,0);},
  gpTotal(){return this.gpBaseTotal+this.gpChildTotal+this.gpParkingTotal+this.gpFoodTotal+this.gpOrderedTotal;},
  isAdmin(){return this.me.role==='ADMIN';},isStaff(){return this.me.role==='STAFF';},
  canWrite(){return this.me.role==='ADMIN'||this.me.role==='RECEPTIONIST';},
  visibleMenu(){return MENU.filter(x=>x.roles.includes(this.me.role));},
  viewTitle(){
    if(this.view==='guestPreview')
        return 'Activitatea clientilor';
    return TITLES[this.view]||'Dashboard';},
  viewDescription(){return DESCRIPTIONS[this.view]||'';},
  columns(){return (COLUMNS[this.view]||[]).map(([key,title])=>({key,title}));},
  canCreate(){if(this.view==='reservations'||this.view==='tasks'||this.view==='guests')return this.canWrite;return this.isAdmin&&['roomTypes','rooms','employees'].includes(this.view);},
  currentFields(){const fields=[...(FORM_FIELDS[this.formResource]||[])];if(this.formResource==='employees'&& !this.editingId)fields.unshift(f('hotelId','Hotel','number',true));if(this.formResource==='guests'&&this.editingId)fields.push(f('active','Activ','checkbox'));if(this.formResource==='employees'&&this.editingId)fields.push(f('active','Activ','checkbox'));if(this.formResource==='tasks'&&this.editingId)return fields.filter(x=>x.key!=='assignedToId');return fields;},
  eligibleAccountEmployees(){return this.accountsLoaded&&this.accountEmployeesLoaded?this.lookup.employees.filter(e=>e.active&&!this.accounts.some(a=>Number(a.employeeId)===Number(e.id))):[];},
  activeGuests(){return this.lookup.guests.filter(g=>g.active);},
  selectedGuests(){

    return this.wizard.guestIds
      .map(id=>this.activeGuests.find(
        g=>Number(g.id)===Number(id)
      ))
      .filter(Boolean);
  },

  wizardAdultTarget(){

    return this.wizardPricingLegacy
      ? Number(this.wizard.guestCount)
      : Number(this.wizard.adultCount);
  },

  wizardChildTarget(){

    return this.wizardPricingLegacy
      ? 0
      : this.wizard.childAges.length;
  },

  wizardAdditionalGuests(){

    const w=this.wizard;

    return this.activeGuests.filter(g=>
      Number(g.id)!==Number(w.primaryGuestId) &&
      !w.childGuestIds.includes(Number(g.id))
    );
  },

  wizardAdultSelected(){

    const w=this.wizard;

    return (safeId(w.primaryGuestId)?1:0)
      + w.adultGuestIds.length;
  },

  wizardChildSelected(){

    return this.wizard.childGuestIds
      .filter(id=>safeId(id)).length;
  },

  wizardGuestsComplete(){

    const w=this.wizard;
    const primary=safeId(w.primaryGuestId);

    if(!primary){
      return false;
    }

    if(this.wizardAdultSelected!==this.wizardAdultTarget){
      return false;
    }

    if(w.childGuestIds.length!==this.wizardChildTarget){
      return false;
    }

    if(this.wizardChildSelected!==this.wizardChildTarget){
      return false;
    }

    const ids=[
      primary,
      ...w.adultGuestIds,
      ...w.childGuestIds
    ].map(Number);

    return ids.length===Number(w.guestCount)
      && new Set(ids).size===ids.length
      && ids.length===w.guestIds.length
      && ids.every(id=>w.guestIds.includes(id))
      && ids.every(id=>this.activeGuests.some(
        g=>Number(g.id)===id
      ));
  },

  wizardParticipantSummary(){

    const w=this.wizard;

    return this.selectedGuests.map(g=>{

      const id=Number(g.id);

      const name=g.firstName+' '+g.lastName;

      if(this.wizardPricingLegacy){
        return name;
      }

      const childIndex=w.childGuestIds.indexOf(id);

      if(childIndex>=0){

        return name+' (copil, '+
          w.childAges[childIndex]+' ani)';
      }

      return name+' (adult)';

    }).join('; ');
  },

  wizardPricingLegacy(){
    return !!this.reservationEditId &&
      this.reservationOriginal?.pricingPolicy === 'LEGACY';
  },

  wizardStayError(){

    const w = this.wizard;

    if(!w.checkIn || !w.checkOut ||
       w.checkIn < this.today ||
       this.wizardNights < 1){

      return 'Selecteaza un interval valid, incepand de astazi.';
    }

    if(!Number.isInteger(Number(w.guestCount)) ||
       Number(w.guestCount) < 1 ||
       Number(w.guestCount) > 20){

      return 'Numarul total de oaspeti trebuie sa fie intre 1 si 20.';
    }

    if(this.wizardPricingLegacy){
      return '';
    }

    if(!Number.isInteger(w.adultCount) ||
       w.adultCount < 1){

      return 'Este necesar cel putin un adult.';
    }

    if(!Number.isInteger(w.childCount) ||
       w.childCount < 0 ||
       w.childAges.length !== w.childCount){

      return 'Numarul copiilor este invalid.';
    }

    if(w.guestCount !== w.adultCount + w.childCount){

      return 'Numarul total de persoane este invalid.';
    }

    if(w.childAges.some(age =>
      age === '' ||
      age === null ||
      !Number.isInteger(Number(age)) ||
      Number(age) < 0 ||
      Number(age) > 17
    )){
      return 'Completeaza varsta fiecarui copil.';
    }

    return '';
  },

  wizardNights(){const a=Date.parse(this.wizard.checkIn),b=Date.parse(this.wizard.checkOut);return Number.isFinite(a)&&Number.isFinite(b)&&b>a?Math.round((b-a)/86400000):0;},
  wizardPrimaryGuest(){return this.selectedGuests.find(g=>g.id===this.wizard.primaryGuestId);},
  selectedAvailableRoom(){return this.wizard.available.find(r=>Number(r.roomId)===Number(this.wizard.roomId));},
  eligibleEmployees(){const room=this.lookup.rooms.find(r=>Number(r.id)===Number(this.detail?.roomId));return this.lookup.employees.filter(e=>e.active&&(!this.detail?.department||e.department===this.detail.department)&&(!room||Number(e.hotelId)===Number(room.hotelId)));},
  statusOptions(){if(!this.detail)return [];const s=this.detail.status;return s==='OPEN'?(this.detail.sourceReservationId==null?['IN_PROGRESS','CANCELLED']:['IN_PROGRESS']):s==='IN_PROGRESS'?['DONE']:[];}
 },
 async mounted(){window.addEventListener('hashchange',this.onHashChange);try{
  this.me=await request('/auth/me');this.ready=true;
  this.view=this.hashView();await Promise.allSettled([this.refreshUnread(),this.loadDashboard()]);
  if(this.view!=='dashboard')await this.loadView();this.startSse();
 }catch(e){this.error=e.message;this.ready=true;}},
 beforeUnmount(){window.removeEventListener('hashchange',this.onHashChange);this.stopSse();},
 methods:{
  async gpLoadCatalog(){

    if(!this.canWrite || this.guestActivityLoading)return;

    this.guestActivityLoading=true;
    this.guestActivityError='';

    try {

        const d=await request('/guest-activity');

        if(!d.reviewSummary ||
           !['parking','orders','requests','reviews'].every(
               k=>Array.isArray(d[k])
           ))throw Error('Raspuns invalid de la server.');

        this.guestActivity=d;

    } catch(e) {

        this.guestActivity=null;
        this.guestActivityError=e.message;

    } finally {
        this.guestActivityLoading=false;
    }
},

guestActivityMoney(n){
    return new Intl.NumberFormat('ro-RO',{
        style:'currency',
        currency:'RON'
    }).format(Number(n));
},

  gpSetChildren(){const n=Number(this.gpStay.children);if(!Number.isInteger(n)||n<0||n>5)return;const ages=this.gpStay.ages.slice(0,n);while(ages.length<n)ages.push('');this.gpStay.ages=ages;},
  async gpCheckAvailability(){
   if(!this.canWrite||this.gpStayError||this.gpAvailBusy)return;
   const seq=++this.gpAvailSeq,key=this.gpCurrentKey,s=this.gpStay;
   const q=new URLSearchParams({checkIn:s.checkIn,checkOut:s.checkOut,guestCount:String(s.adults+s.children)});
   this.gpAvailBusy=true;this.gpAvailError='';this.gpAvailKey='';this.gpAvail=[];
   try{const result=await request('/rooms/availability?'+q);if(!Array.isArray(result))throw Error('Răspuns de disponibilitate neașteptat.');if(seq===this.gpAvailSeq&&key===this.gpCurrentKey){this.gpAvail=result;this.gpAvailKey=key;}}
   catch(e){if(seq===this.gpAvailSeq&&key===this.gpCurrentKey)this.gpAvailError=e.message||'Nu s-a putut verifica disponibilitatea.';}
   finally{if(seq===this.gpAvailSeq)this.gpAvailBusy=false;}
  },
  gpChooseSpot(spot){if(!spot.occupied)this.gpParking=this.gpParking===spot.code?null:spot.code;},
  gpChangeQty(id,delta){if(!this.gpDishes.some(d=>d.id===id))return;const next=Math.max(0,Math.min(10,(Number(this.gpCart[id])||0)+delta));if(next)this.gpCart[id]=next;else delete this.gpCart[id];},
  gpSimulateOrder(){if(!this.canWrite||!this.gpCartLines.length)return;this.gpOrders.push({id:++this.gpOrderCounter,lines:this.gpCartLines.map(d=>({...d})),total:this.gpFoodTotal,delivery:this.gpDelivery,status:'NEW'});this.gpCart={};this.gpTab='kitchen';},
  gpAdvanceOrder(id){if(!this.canWrite)return;const o=this.gpOrders.find(x=>x.id===id);const next={NEW:'PREPARING',PREPARING:'READY',READY:'DELIVERED'};if(o&&next[o.status])o.status=next[o.status];},
  gpCancelOrder(id){if(!this.canWrite)return;const o=this.gpOrders.find(x=>x.id===id);if(o&&o.status==='NEW')o.status='CANCELLED';},
  gpOrderLabel(status){return {NEW:'Nouă',PREPARING:'În preparare',READY:'Pregătită',DELIVERED:'Servită',CANCELLED:'Anulată'}[status]||status;},
  gpMapLink(name){return 'https://www.google.com/maps/search/?api=1&query='+encodeURIComponent(name+' România');},
  gpReset(){this.gpAvailSeq++;this.gpAvailBusy=false;this.gpStay={checkIn:this.today,checkOut:gpAddDays(this.today,4),adults:2,children:0,ages:[]};this.gpAvail=[];this.gpAvailKey='';this.gpAvailError='';this.gpParking=null;this.gpCart={};this.gpCategory='Toate';this.gpDelivery='room';this.gpServices=[];this.gpOrders=[];this.gpOrderCounter=0;},
  roleLabel(s){return LAB[s]||s||'—';},
  labelValue(s){if(s===true)return 'Da';if(s===false)return 'Nu';return LAB[s]||String(s??'—').replace(/_/g,' ');},
  formatStayDate(s){return /^\d{4}-\d{2}-\d{2}$/.test(s||'')?s.split('-').reverse().join('.'):'—';},
  syncWizardPrimaryGuest(){

    const w=this.wizard;

    const activeIds=new Set(
      this.activeGuests.map(g=>Number(g.id))
    );

    const primary=safeId(w.primaryGuestId);

    if(!primary || !activeIds.has(primary)){

      w.primaryGuestId='';
      w.adultGuestIds=[];
      w.childGuestIds=Array(this.wizardChildTarget).fill('');
      w.guestIds=[];

      return;
    }

    w.primaryGuestId=primary;

    const used=new Set([primary]);

    // Copiii sunt pastrati in pozitiile lor.
    w.childGuestIds=Array.from(
      {length:this.wizardChildTarget},
      (_,i)=>{

        const id=safeId(w.childGuestIds[i]);

        if(!id || !activeIds.has(id) || used.has(id)){
          return '';
        }

        used.add(id);

        return id;
      }
    );

    const maxAdults=Math.max(
      0,
      this.wizardAdultTarget-1
    );

    const additionalAdults=[];

    for(const value of w.adultGuestIds){

      const id=safeId(value);

      if(!id ||
         !activeIds.has(id) ||
         used.has(id) ||
         additionalAdults.length>=maxAdults){
        continue;
      }

      additionalAdults.push(id);

      used.add(id);
    }

    w.adultGuestIds=additionalAdults;

    // Lista trimisa catre backend include toate persoanele.
    w.guestIds=[
      primary,
      ...w.adultGuestIds,
      ...w.childGuestIds.filter(id=>safeId(id))
    ];
  },

  selectWizardPrimaryGuest(value){

    const w=this.wizard;

    const previous=safeId(w.primaryGuestId);

    const next=safeId(value);

    if(!next){

      w.primaryGuestId='';

      this.syncWizardPrimaryGuest();

      this.error='';

      return;
    }

    if(!this.activeGuests.some(
      g=>Number(g.id)===next
    )){
      return;
    }

    if(w.childGuestIds.includes(next)){
      return;
    }

    const wasAdditional=w.adultGuestIds.includes(next);

    w.adultGuestIds=w.adultGuestIds.filter(
      id=>id!==next
    );

    if(wasAdditional && previous){
      w.adultGuestIds.push(previous);
    }

    w.primaryGuestId=next;

    this.syncWizardPrimaryGuest();

    this.error='';
  },

  toggleWizardAdditionalGuest(value,checked){

    const w=this.wizard;

    const id=safeId(value);

    if(!w.primaryGuestId ||
       !id ||
       id===Number(w.primaryGuestId) ||
       w.childGuestIds.includes(id)){
      return;
    }

    if(!this.activeGuests.some(
      g=>Number(g.id)===id
    )){
      return;
    }

    if(checked){

      if(!w.adultGuestIds.includes(id) &&
         this.wizardAdultSelected<this.wizardAdultTarget){

        w.adultGuestIds.push(id);
      }

    }else{

      w.adultGuestIds=w.adultGuestIds.filter(
        guestId=>guestId!==id
      );
    }

    this.syncWizardPrimaryGuest();

    this.error='';
  },

  wizardChildOptions(index){

    const w=this.wizard;

    return this.activeGuests.filter(g=>{

      const id=Number(g.id);

      return id!==Number(w.primaryGuestId)
        && !w.adultGuestIds.includes(id)
        && !w.childGuestIds.some(
          (childId,i)=>i!==index &&
          Number(childId)===id
        );
    });
  },

  selectWizardChild(index,value){

    const w=this.wizard;

    if(!w.primaryGuestId ||
       !Number.isInteger(index) ||
       index<0 ||
       index>=this.wizardChildTarget){
      return;
    }

    const id=safeId(value);

    if(id && !this.wizardChildOptions(index).some(
      g=>Number(g.id)===id
    )){
      return;
    }

    w.childGuestIds[index]=id||'';

    this.syncWizardPrimaryGuest();

    this.error='';
  },

  wizardChildDiscountLabel(age){

    const n=Number(age);

    return n<=5
      ? 'Cazare gratuita'
      : n<=11
        ? 'Reducere 50%'
        : 'Reducere 25%';
  },

  async loadWizardGuests(){

    const result = await this.useBusy(async () => {

        const guests = new Map();

        let page = 0;

        while(true){

            const q = new URLSearchParams({
                active: 'true',
                page: String(page),
                size: '100'
            });

            const data = normalList(
                await request('/guests?' + q)
            );

            for(const guest of data.items){

                if(guest.active){
                    guests.set(
                        Number(guest.id),
                        guest
                    );
                }
            }

            if(
                !data.items.length ||
                (page + 1) * 100 >= data.total
            ){
                break;
            }

            page++;
        }

        return [...guests.values()];
    });

    if(result === null){
        return false;
    }

    this.lookup.guests = result;

    return true;
  },
  
  formatDateTime(s){if(!s)return '—';const d=new Date(s);return Number.isNaN(d.getTime())?String(s):new Intl.DateTimeFormat('ro-RO',{dateStyle:'short',timeStyle:'short',timeZone:'Europe/Bucharest'}).format(d);},
  formatMoney(s){if(s===null||s===undefined)return '—';const n=Number(s);return Number.isFinite(n)?new Intl.NumberFormat('ro-RO',{style:'currency',currency:'RON',maximumFractionDigits:2}).format(n):s;},
  formatValue(item,key){const val=item[key];if(val===null||val===undefined)return '—';if(key==='baseRate'||key==='totalAmount'||key==='nightlyRate')return this.formatMoney(val);if(typeof val==='boolean')return val?'Da':'Nu';if(key==='dueAt'||key==='createdAt')return this.formatDateTime(val);if(key==='department'||key==='type')return this.labelValue(val);return val;},
  taskDetailRows(){
    const t=this.detail||{};
    const room=(this.lookup.rooms||[]).find(
      r=>Number(r.id)===Number(t.roomId)
    );
    const employee=(this.lookup.employees||[]).find(
      e=>Number(e.id)===Number(t.assignedToId)
    );

    const date=v=>v?this.formatDateTime(v):'—';
    const ref=v=>v==null?'—':'#'+v;

    const types={
      CLEANING:'Curățenie',
      MAINTENANCE:'Mentenanță',
      GUEST_SERVICE:'Servicii oaspeți'
    };

    return [
      ['Titlu',t.title||'—'],
      ['Descriere',t.description||'—'],
      ['Cameră',room?room.number:ref(t.roomId)],
      ['Tip sarcină',types[t.type]||this.labelValue(t.type)],
      ['Departament',this.labelValue(t.department)],
      ['Prioritate',this.labelValue(t.priority)],
      ['Stare',this.labelValue(t.status)],
      ['Responsabil',t.assignedToId==null?'Nerepartizată':
        employee?employee.firstName+' '+employee.lastName:
        'Angajat #'+t.assignedToId],
      ['Termen limită',date(t.dueAt)],
      ['Creat la',date(t.createdAt)],
      ['Actualizat la',date(t.updatedAt)],
      ['Finalizat la',date(t.completedAt)],
      ['Rezervare sursă',ref(t.sourceReservationId)],
      ['ID cont creator',ref(t.createdById)],
      ['Interacțiune AI',ref(t.aiInteractionId)],
      ['Versiune',t.version??'—']
    ];
  },
  reservationDetailLabel(key){

    const labels={
      status:'Stare rezervare',
      participants:'Participan\u021bii rezerv\u0103rii',
      pricingPolicy:'Politic\u0103 tarifar\u0103',
      adultCount:'Num\u0103r adul\u021bi',
      childCount:'Num\u0103r copii',
      childAges:'V\u00e2rste copii',
      baseRateSnapshot:'Tarif standard/noapte',
      adultsAmount:'Cost total adul\u021bi',
      childrenAmount:'Cost total copii',
      longStayDiscountAmount:'Reducere sejur lung'
    };

    return Object.prototype.hasOwnProperty.call(labels,key)
      ? labels[key]
      : this.labelValue(key);
  },

  reservationDetailValue(key,val){

    if(val===null || val===undefined){
      return '\u2014';
    }

    if([
      'nightlyRate',
      'totalAmount',
      'baseRateSnapshot',
      'adultsAmount',
      'childrenAmount',
      'longStayDiscountAmount'
    ].includes(key)){
      return this.formatMoney(val);
    }

    if(key==='status'){
      return this.labelValue(val);
    }

    if(key==='pricingPolicy'){

      return val==='DYNAMIC_V1'
        ? 'Tarifare dinamic\u0103'
        : val==='LEGACY'
          ? 'Tarifare istoric\u0103 per camer\u0103'
          : String(val);
    }

    if(key==='checkIn' || key==='checkOut'){
      return this.formatStayDate(val);
    }

    if(key==='childAges' && Array.isArray(val)){

      return val.length
        ? val.map(age=>
            age+(Number(age)===1?' an':' ani')
          ).join(', ')
        : '\u2014';
    }

    return Array.isArray(val)
      ? val.join(', ')
      : typeof val==='object'
        ? JSON.stringify(val)
        : String(val);
  },

  reservationParticipantName(p){

    const name=[
      p?.firstName,
      p?.lastName
    ].filter(Boolean).join(' ').trim();

    return name || (
      p?.guestId!=null
        ? 'Oaspete #'+p.guestId
        : 'Oaspete neidentificat'
    );
  },

  reservationParticipantRole(p){

    const primary=
      p?.primary===true ||
      (
        p?.guestId!=null &&
        Number(p.guestId)===
          Number(this.detail?.primaryGuestId)
      );

    let role='Neclasificat';

    if(p?.participantType==='ADULT'){
      role='Adult';
    }

    if(p?.participantType==='CHILD'){

      role='Copil';

      if(
        p.childAge!==null &&
        p.childAge!==undefined &&
        p.childAge!==''
      ){

        const age=Number(p.childAge);

        if(Number.isInteger(age) && age>=0 && age<=17){

          role+=' \u00b7 '+age+
            (age===1?' an':' ani');
        }
      }
    }

    return role+(primary?' \u00b7 Titular':'');
  },
  resourceTitle(v){return TITLES[v]||v;},
  hashView(){const v=decodeURIComponent(location.hash.slice(1));return this.visibleMenu.some(x=>x.id===v)?v:'dashboard';},
  onHashChange(){
   const view=this.hashView();
   if(view!==this.view)this.changeView(view);
  },
  navigate(view){
   if(!this.visibleMenu.some(item=>item.id===view))return;
   location.hash=view;
   return this.changeView(view);
  },
  changeView(view){
   this.viewRevision++;
   this.listRevision++;
   this.sseEpoch++;
   this.view=view;
   this.modal=null;
   this.detail=null;
   this.returnToWizard=false;
   this.error='';
   this.message='';
   this.items=[];
   this.total=0;
   this.listLoading=false;
   this.listError='';
   this.resetFilters();
   if(!this.busy||PATHS[view])return this.loadView();
  },
  showToast(s){this.toast=s;setTimeout(()=>{if(this.toast===s)this.toast='';},4500);},
  async useBusy(action,success){
   if(this.busy)return null;
   const revision=this.viewRevision;
   this.sseEpoch++;
   this.busy=true;
   this.error='';
   this.lastErrorStatus=0;
   try{
    const result=await action();
    if(revision!==this.viewRevision)return null;
    if(success){this.message=success;this.showToast(success);}
    return result;
   }catch(e){
    if(revision===this.viewRevision){
     this.lastErrorStatus=Number(e?.status||0);
     this.error=e.message||String(e);
     if(this.lastErrorStatus===409)this.error+=' Reîncarcă datele și încearcă din nou.';
    }
    return null;
   }finally{
    this.busy=false;
    if(revision!==this.viewRevision&&!PATHS[this.view])void this.loadView();
   }
  },
  async logout(){await this.useBusy(async()=>{await request('/auth/logout','POST');this.stopSse();window.location.replace('/login.html');});},
  async refreshUnread(){try{const d=normalList(await request('/notifications?unread=true&page=0&size=1'));this.unreadCount=d.total;}catch(e){/* nu întrerupe dashboardul pentru o eroare de notificare */}},
  async loadDashboard(accept){
   if(typeof accept!=='function'){
    const epoch=++this.sseEpoch;
    accept=()=>this.view==='dashboard'&&this.sseEpoch===epoch;
   }
   const [rooms,reservations,tasks]=await Promise.all([
    this.isStaff?null:request('/rooms?operationalStatus=ACTIVE&page=0&size=1').catch(()=>null),
    this.isStaff?null:request('/reservations?status=CONFIRMED&page=0&size=1').catch(()=>null),
    request('/tasks?status=OPEN&page=0&size=1').catch(()=>null)
   ]);
   if(!accept())return;
   this.dashboardStats.rooms=rooms?normalList(rooms).total:'-';
   this.dashboardStats.reservations=reservations?normalList(reservations).total:'-';
   this.dashboardStats.tasks=tasks?normalList(tasks).total:'-';
  },
  async loadView(){if(['roomTypes','rooms','guests','employees','reservations','tasks'].includes(this.view))return this.loadList();if(this.view==='notifications')return this.loadNotifications();if(this.view==='reports')return this.loadReport();if(this.view==='settings')return this.loadHotel();if(this.view==='accounts')return this.loadAccounts();if(this.view==='ai')return this.loadAiRooms();if(this.view==='guestPreview')return this.gpLoadCatalog();if(this.view==='dashboard')return this.loadDashboard();},
  resetFilters(){
   this.page=0;
   this.listFilters='';
   this.filterText='';
   this.filterStatus='';
   this.filterRoomTypeId='';
   this.filterPriority='';
   this.filterFrom='';
   this.filterTo='';
   this.filterGuestId='';
  },
  clearFilters(){
   this.resetFilters();
   return this.loadList();
  },
  applyFilters(){
   const q=new URLSearchParams();
   if(this.view==='roomTypes'){
    if(this.filterText)q.set('name',this.filterText);
    if(this.filterStatus!==''){
     const capacity=safeId(this.filterStatus);
     if(!capacity||capacity>2147483647){
      this.listError='Introdu o capacitate întreagă pozitivă, de cel mult 2147483647.';
      return;
     }
     q.set('capacity',String(capacity));
    }
   }
   if(this.view==='rooms'){
    if(this.filterText)q.set('number',this.filterText);
    if(this.filterStatus)q.set('operationalStatus',this.filterStatus);
    if(safeId(this.filterRoomTypeId))q.set('roomTypeId',String(this.filterRoomTypeId));
   }
   if(this.view==='guests'){
    if(this.filterText)q.set('lastName',this.filterText);
    if(this.filterStatus)q.set('active',this.filterStatus);
   }
   if(this.view==='tasks'){
    if(this.filterStatus)q.set('status',this.filterStatus);
    if(this.filterPriority)q.set('priority',this.filterPriority);
   }
   if(this.view==='reservations'){
    if(this.filterFrom&&this.filterTo&&this.filterFrom>=this.filterTo){
     this.listError='Data de sfârșit trebuie să fie după data de început.';
     return;
    }
    if(safeId(this.filterText))q.set('roomId',String(this.filterText));
    if(this.filterStatus)q.set('status',this.filterStatus);
    if(this.filterFrom)q.set('from',this.filterFrom);
    if(this.filterTo)q.set('to',this.filterTo);
    if(safeId(this.filterGuestId))q.set('guestId',String(this.filterGuestId));
   }
   this.page=0;
   this.listFilters=q.toString();
   return this.loadList();
  },
  listQuery(){
   const q=new URLSearchParams(this.listFilters);
   q.set('page',String(this.page));
   q.set('size',String(this.pageSize));
   return '?'+q.toString();
  },
  async loadList(){
   const path=PATHS[this.view];
   if(!path)return;
   const revision=++this.listRevision;
   this.sseEpoch++;
   this.items=[];
   this.total=0;
   this.listError='';
   this.listLoading=true;
   try{
    const result=normalList(await request(path+this.listQuery()));
    if(revision!==this.listRevision)return;
    const lastPage=Math.max(0,Math.ceil(result.total/this.pageSize)-1);
    if(this.page>lastPage){
     this.page=lastPage;
     return this.loadList();
    }
    this.items=result.items;
    this.total=result.total;
   }catch(e){
    if(revision===this.listRevision)this.listError=e.message;
   }finally{
    if(revision===this.listRevision)this.listLoading=false;
   }
  },
  async loadLookups(which){
   const revision=this.viewRevision;
   const results=await Promise.all(which.map(async name=>[name,await loadAllPages(PATHS[name])]));
   if(revision===this.viewRevision)Object.assign(this.lookup,Object.fromEntries(results));
  },
  fieldOptions(field){if(ENUMS[field.source])return ENUMS[field.source].map(value=>({value,label:this.labelValue(value)}));const list=this.lookup[field.source]||[];return list.map(item=>({value:item.id,label:field.source==='roomTypes'?item.name+' · '+item.capacity+' pers.':field.source==='rooms'?'Camera '+item.number:field.source==='employees'?item.firstName+' '+item.lastName+' · '+item.department:item.firstName+' '+item.lastName}));},
  suggestRoomFloor(field,value){
   if(this.formResource!=='rooms'||field.key!=='number')return;
   // Conventie optionala: ultimele doua cifre reprezinta camera de pe etaj.
   const number=String(value).trim();
   if(/^\d{3,4}$/.test(number))this.form.floor=Number(number.slice(0,-2));
  },
  canEditItem(item){if(this.view==='reservations')return this.canWrite&&item.status==='CONFIRMED';if(this.view==='tasks')return this.canWrite;return (this.isAdmin||this.view==='guests'&&this.canWrite)&&this.view!=='reservations';},
  canDeleteItem(item){if(this.view==='tasks')return this.canWrite&&item.status==='OPEN'&&item.assignedToId==null&&item.sourceReservationId==null&&item.aiInteractionId==null;if(this.view==='reservations')return false;return this.isAdmin||this.view==='guests'&&this.canWrite;},
  canAssign(item){return this.canWrite&&item.status==='OPEN';},
  canStatus(item){return ['OPEN','IN_PROGRESS'].includes(item.status)&& (this.canWrite||Number(item.assignedToId)===Number(this.me.employeeId));},
  async openCreate(){
   const resource=this.view;
   const sources=resource==='tasks'?['rooms','employees']:resource==='rooms'?['roomTypes']:[];
   if(!await this.useBusy(async()=>{await this.loadLookups(sources);return true;}))return;
   this.editingId=null;
   this.formResource=resource;
   this.form={};
   for(const field of this.currentFields){
    this.form[field.key]=field.type==='checkbox'?true:
     field.key==='hotelId'?this.hotelId:
     field.key==='priority'?'NORMAL':
     field.key==='dueAt'?asLocalDatetime(new Date(Date.now()+86400000).toISOString()):
     field.key==='operationalStatus'?'ACTIVE':
     field.key==='department'?'HOUSEKEEPING':
     field.key==='type'?'CLEANING':'';
   }
   this.modal='form';
  },
  async openEdit(item){
   const resource=this.view;
   if(resource==='reservations')return this.openReservationEdit(item);
   const sources=resource==='tasks'?['rooms']:resource==='rooms'?['roomTypes']:[];
   if(!await this.useBusy(async()=>{await this.loadLookups(sources);return true;}))return;
   this.editingId=item.id;
   this.formResource=resource;
   this.form={...item};
   if(resource==='tasks')this.form.dueAt=asLocalDatetime(item.dueAt);
   this.modal='form';
  },
  async openDetails(item){
   const resource=this.view;
   const result=await this.useBusy(async()=>{
    if(resource==='tasks'&&this.canWrite){
     await this.loadLookups(['rooms','employees']).catch(()=>{});
    }
    return request(PATHS[resource]+'/'+item.id);
   });
   if(result){this.detail=result;this.modal='details';}
  },
  closeModal(){

    if(this.busy){
        return;
    }

    if(
        this.modal === 'form' &&
        this.returnToWizard
    ){

        this.modal = 'wizard';
        this.returnToWizard = false;
        this.error = '';

        return;
    }

    this.modal = null;
    this.returnToWizard = false;
    this.actionValue = '';
  },
  normalizeForm(){const result={};const fields=this.currentFields;
    for(const fld of fields){let x=this.form[fld.key];if(fld.type==='number'||fld.source==='rooms'||fld.source==='roomTypes'||fld.source==='employees')x=numberOrNull(x);if(fld.key==='dueAt')x=toInstant(x);if(fld.type==='checkbox')x=Boolean(x);if(x==='')x=null;result[fld.key]=x;}
    if(this.formResource==='rooms'&&this.editingId)result.version=this.form.version;
    if(this.formResource==='tasks'){if(this.editingId){result.expectedVersion=this.form.version;delete result.assignedToId;}else if(result.assignedToId===null){delete result.assignedToId;}}
    return result;
  },
  async saveForm(){const resource=this.formResource;const id=this.editingId;const payload=this.normalizeForm();const wasWizard=this.returnToWizard;
   const result=await this.useBusy(()=>request(PATHS[resource]+(id?'/'+id:''),id?'PUT':'POST',payload),id?'Înregistrarea a fost actualizată.':'Înregistrarea a fost creată.');
   if(!result)return;
   this.modal=null;this.returnToWizard=false;
   if(wasWizard && resource==='guests'){

    const id=safeId(result.id);

    this.lookup.guests=this.lookup.guests.filter(
      g=>Number(g.id)!==id
    );

    this.lookup.guests.push(result);

    const childIndex=this.wizard.newChildIndex;

    if(childIndex!==null){

      this.selectWizardChild(childIndex,id);

    }else if(!this.wizard.primaryGuestId){

      this.selectWizardPrimaryGuest(id);

    }else if(
      this.wizardAdultSelected<this.wizardAdultTarget
    ){

      this.toggleWizardAdditionalGuest(id,true);
    }

    this.wizard.newChildIndex=null;

    this.syncWizardPrimaryGuest();

    this.modal='wizard';
}
   else await this.loadList();
  },
  async removeItem(item){
   const path=PATHS[this.view]+'/'+item.id;
   if(!window.confirm('Confirmi ștergerea înregistrării #'+item.id+'?'))return;
   const deleted=await this.useBusy(async()=>{
    await request(path,'DELETE');
    return true;
   },'Înregistrarea a fost ștearsă.');
   if(deleted)await this.loadList();
  },
  async openAssign(item){
   const detail=await this.useBusy(async()=>{
    await this.loadLookups(['employees','rooms']);
    return request('/tasks/'+item.id);
   });
   if(!detail)return;
   this.detail=detail;
   this.actionValue='';
   this.modal='assign';
  },
  async openStatus(item){this.error='';const d=await this.useBusy(()=>request('/tasks/'+item.id));if(!d)return;this.detail=d;this.actionValue=this.statusOptions[0]||'';this.modal='status';},
  async submitTaskAction(){if(!this.detail||!this.actionValue)return;
   const assign=this.modal==='assign';const data=assign?{employeeId:safeId(this.actionValue),expectedVersion:this.detail.version}:{status:this.actionValue,expectedVersion:this.detail.version};
   const id=this.detail.id;const result=await this.useBusy(()=>request('/tasks/'+id+'/'+(assign?'assign':'status'),'POST',data),'Sarcina a fost actualizată.');if(result){this.modal=null;await this.loadList();}
  },
  async reservationAction(item,action){const names={'check-in':'check-in','check-out':'check-out',cancel:'anularea'};
   if(!window.confirm('Confirmi operația '+names[action]+' pentru rezervarea #'+item.id+'?'))return;
   const full=await this.useBusy(()=>request('/reservations/'+item.id));if(!full)return;
   const result=await this.useBusy(()=>request('/reservations/'+item.id+'/'+action,'POST',{expectedVersion:full.version}),'Operația '+names[action]+' a fost executată.');if(result)await this.loadList();
  },
  syncWizardComposition(){

    const w = this.wizard;

    if(this.wizardPricingLegacy){
      return;
    }

    if(!Number.isInteger(w.childCount) ||
       w.childCount < 0 ||
       w.childCount > 19){
      return;
    }

    const ages = w.childAges.slice(0,w.childCount);

    while(ages.length < w.childCount){
      ages.push('');
    }

    w.childAges = ages;

    w.guestCount = Number(w.adultCount) + w.childCount;
  },

  wizardAvailabilityPath(){

    const w = this.wizard;

    const q = new URLSearchParams({
      checkIn:w.checkIn,
      checkOut:w.checkOut,
      guestCount:String(w.guestCount)
    });

    if(this.reservationEditId){

      q.set(
        'reservationId',
        String(this.reservationEditId)
      );
    }

    if(!this.wizardPricingLegacy){

      q.set('adultCount',String(w.adultCount));

      for(const age of w.childAges){

        q.append('childAges',String(Number(age)));
      }
    }

    return '/rooms/availability?' + q.toString();
  },

  resetWizard(){this.reservationEditId=null;this.reservationVersion=null;this.reservationOriginal=null;this.wizard={step:1,checkIn:this.today,checkOut:'',guestCount:1,adultCount:1,childCount:0,childAges:[],available:[],roomId:'',guestIds:[],adultGuestIds:[],childGuestIds:[],newChildIndex:null,primaryGuestId:''};},
  openWizard(){this.error='';this.resetWizard();this.modal='wizard';},
  async openReservationEdit(item){
   const result=await this.useBusy(async()=>{
    const full=await request('/reservations/'+item.id);
    const room=await request('/rooms/'+full.roomId).catch(()=>null);
    return {full,room};
   });
   if(!result)return;
   const {full,room}=result;
   this.resetWizard();this.reservationEditId=full.id;this.reservationVersion=full.version;
   this.reservationOriginal={
      roomId:full.roomId,
      nightlyRate:full.nightlyRate,
      pricingPolicy:full.pricingPolicy,
      baseRateSnapshot:full.baseRateSnapshot,
      number:room?.number??null
    };
   this.wizard={
      step:1,
      checkIn:full.checkIn,
      checkOut:full.checkOut,
      guestCount:Number(full.guestCount),
      adultCount:Number(full.adultCount ?? full.guestCount),
      childCount:Array.isArray(full.childAges)?full.childAges.length:0,
      childAges:Array.isArray(full.childAges)?[...full.childAges]:[],
      available:[],
      roomId:full.roomId,
      guestIds:full.guestIds.map(Number),
      primaryGuestId:Number(full.primaryGuestId),
      adultGuestIds:[],
      childGuestIds:[],
      newChildIndex:null
    };

    const w=this.wizard;

    const participants=Array.isArray(full.participants)
      ? full.participants
      : [];

    // Rezervarile vechi fara copii isi pastreaza
    // participantii selectati.
    if(full.pricingPolicy==='LEGACY' ||
       w.childAges.length===0){

      w.adultGuestIds=w.guestIds.filter(
        id=>id!==w.primaryGuestId
      );

    }else{

      // Restauram numai clasificarile existente.
      // Nu presupunem identitatea copiilor istorici.
      const children=participants.filter(
        p=>p.participantType==='CHILD'
      );

      const usedChildren=new Set();

      w.childGuestIds=w.childAges.map(age=>{

        const found=children.find(p=>
          Number(p.childAge)===Number(age) &&
          !usedChildren.has(Number(p.guestId))
        );

        if(!found){
          return '';
        }

        const id=Number(found.guestId);

        usedChildren.add(id);

        return id;
      });

      w.adultGuestIds=participants
        .filter(p=>p.participantType==='ADULT')
        .map(p=>Number(p.guestId))
        .filter(id=>id!==w.primaryGuestId);
    }this.modal='wizard';
  },
  async wizardNext(){

    if(this.wizard.step===1){

      this.syncWizardComposition();

      if(this.wizardStayError){

        this.error=this.wizardStayError;

        return;
      }

      const available=await this.useBusy(
        ()=>request(this.wizardAvailabilityPath())
      );

      if(!Array.isArray(available)){
        return;
      }

      this.wizard.available=available;

      if(!available.some(
        r=>Number(r.roomId)===Number(this.wizard.roomId)
      )){
        this.wizard.roomId='';
      }

      this.wizard.step=2;

      return;
    }

   if(this.wizard.step===2){if(!this.wizard.roomId||!this.wizard.available.some(r=>Number(r.roomId)===Number(this.wizard.roomId))){this.error='Selectează o cameră din lista disponibilă.';return;}this.error='';if(!(await this.loadWizardGuests())){
        return;
    }

    this.syncWizardPrimaryGuest();this.wizard.step=3;return;}
   if(this.wizard.step===3){this.syncWizardPrimaryGuest();if(this.wizard.guestIds.length!==Number(this.wizard.guestCount)||new Set(this.wizard.guestIds).size!==this.wizard.guestIds.length){this.error='Selectează exact '+this.wizard.guestCount+' oaspeți diferiți.';return;}
    if(!this.wizard.guestIds.includes(this.wizard.primaryGuestId)){this.error='Titularul trebuie să fie unul dintre oaspeții selectați.';return;}
    this.error='';this.wizard.step=4;
   }
  },
  async openGuestFromWizard(childIndex=null){

    const w=this.wizard;

    if(childIndex!==null){

      if(!Number.isInteger(childIndex) ||
         childIndex<0 ||
         childIndex>=this.wizardChildTarget ||
         !this.wizardPrimaryGuest){
        return;
      }
    }

    w.newChildIndex=childIndex;

    this.returnToWizard=true;

    this.formResource='guests';

    this.editingId=null;

    this.form={
      firstName:'',
      lastName:'',
      email:'',
      phone:childIndex!==null
        ? this.wizardPrimaryGuest.phone||''
        : ''
    };

    this.error='';

    this.modal='form';
  },

  async saveReservation(){

    if(!this.wizardGuestsComplete){

      this.error='Selecteaza titularul si numarul corect de oaspeti.';

      this.wizard.step=3;

      return;
    }

    if(this.wizardStayError){

      this.error=this.wizardStayError;

      this.wizard.step=1;

      return;
    }

    const w=this.wizard;

    const payload={

      roomId:safeId(w.roomId),

      guestIds:w.guestIds.map(Number),

      primaryGuestId:safeId(w.primaryGuestId),

      checkIn:w.checkIn,

      checkOut:w.checkOut
    };

    if(!this.wizardPricingLegacy){

      payload.adultCount=Number(w.adultCount);

      payload.childAges=w.childAges.map(Number);

      payload.childGuestAges=Object.fromEntries(
        w.childGuestIds.map((id,index)=>[
          String(id),
          Number(w.childAges[index])
        ])
      );
    }

    const edit=this.reservationEditId;

    if(edit){

      payload.expectedVersion=this.reservationVersion;
    }

    const result=await this.useBusy(
      ()=>request(
        '/reservations'+(edit?'/'+edit:''),
        edit?'PUT':'POST',
        payload
      ),
      edit?'Rezervarea a fost modificata.':'Rezervarea a fost confirmata.'
    );

    if(!result){

      if(this.lastErrorStatus===409){

        this.wizard.step=2;

        try{

          const fresh=await request(
            this.wizardAvailabilityPath()
          );

          if(Array.isArray(fresh)){

            this.wizard.available=fresh;

            if(!fresh.some(
              r=>Number(r.roomId)===Number(w.roomId)
            )){
              this.wizard.roomId='';
            }
          }

        }catch{
          // Pastram mesajul original al conflictului.
        }
      }

      return;
    }

    this.modal=null;

    this.resetWizard();

    this.view='reservations';

    await this.loadList();
  },

  async loadNotifications(){const q=new URLSearchParams({unread:String(this.onlyUnread),page:String(this.notificationPage),size:'20'});
   await this.useBusy(async()=>{const d=normalList(await request('/notifications?'+q));this.notifications=d.items;this.notificationTotal=d.total;});await this.refreshUnread();
  },
  notificationInfo(n){if(!n.payloadJson)return '';try{const p=JSON.parse(n.payloadJson);return Object.entries(p).slice(0,3).map(([k,v])=>k+': '+v).join(' · ');}catch{return String(n.payloadJson).slice(0,130);}},
  async markRead(n){await this.useBusy(()=>request('/notifications/'+n.id+'/read','PATCH'),'Notificare marcată ca citită.');if(!this.error){await this.loadNotifications();}},
  async openNotificationResource(notification){
   const targets={TASK:'tasks',RESERVATION:'reservations',ROOM:'rooms'};
   const target=targets[notification.entityType];
   const id=safeId(notification.entityId);
   if(!target||!id||!this.visibleMenu.some(item=>item.id===target))return;
   const loading=this.navigate(target);
   const revision=this.viewRevision;
   await loading;
   if(revision!==this.viewRevision)return;
   const detail=await this.useBusy(()=>request(PATHS[target]+'/'+id));
   if(detail){this.detail=detail;this.modal='details';}
  },

  stopSse(){
    if(this.sseCleanup)this.sseCleanup();
    if(this.sse)this.sse.close();
    this.sseCleanup=null;
    this.sse=null;
    this.sseConnected=false;
    this.sseEpoch++;
  },

  startSse(){
    this.stopSse();

    const sse=new EventSource(
      API+'/notifications/stream',
      {withCredentials:true}
    );

    this.sse=sse;

    const seen=new Set();

    let timer=null;
    let pending=false;
    let running=false;
    let stopped=false;

    const active=()=>!stopped&&this.sse===sse;

    const schedule=(delay=250)=>{
      if(!active()||!this.sseConnected||
         timer!==null||running||!pending)return;

      timer=setTimeout(()=>{
        timer=null;
        flush();
      },delay);
    };

    const flush=async()=>{
      if(!active()||!this.sseConnected||running)return;

      // Nu intervenim in timpul editarii sau salvarii.
      if(this.busy||this.listLoading||(this.modal&&this.modal!=='details')){
        schedule(750);
        return;
      }

      pending=false;
      running=true;

      const view=this.view;
      const modal=this.modal;
      const detail=this.detail;
      const epoch=this.sseEpoch;

      const listView=[
        'tasks','rooms','reservations'
      ].includes(view);

      const queryFor=()=>{
        if(listView)return this.listQuery();

        if(view==='notifications'){
          return '?'+new URLSearchParams({
            unread:String(this.onlyUnread),
            page:String(this.notificationPage),
            size:'20'
          });
        }

        return '';
      };

      const query=queryFor();

      const valid=()=>active()&&
        this.sseConnected&&
        !this.busy&&!this.listLoading&&
        this.sseEpoch===epoch&&
        this.view===view&&
        this.modal===modal&&
        queryFor()===query;

      try{
        // Contorul notificarii curente.
        try{
          const count=normalList(await request(
            '/notifications?unread=true&page=0&size=1'
          ));

          if(valid())this.unreadCount=count.total;
        }catch(e){
          console.warn('[SSE WEB] Contor:',e.message);
        }

        if(!valid()){
          pending=true;
          return;
        }

        // Actualizare fara resetarea filtrelor.
        if(listView){
          const d=normalList(await request(PATHS[view]+query));

          if(!valid()){
            pending=true;
            return;
          }

          this.items=d.items;
          this.listError='';
          this.total=d.total;

        }else if(view==='notifications'){
          const d=normalList(await request(
            '/notifications'+query
          ));

          if(!valid()){
            pending=true;
            return;
          }

          this.notifications=d.items;
          this.notificationTotal=d.total;

        }else if(view==='dashboard'){
          await this.loadDashboard(valid);
        }

        if(!valid()){
          pending=true;
          return;
        }

        // Actualizam numai detaliile, nu formularele.
        if(modal==='details'&&listView&&detail&&safeId(detail.id)){
          try{
            const d=await request(PATHS[view]+'/'+detail.id);

            if(valid()&&this.detail===detail){
              this.detail=d;
            }
          }catch(e){
            if(valid()&&this.detail===detail&&
               [403,404].includes(Number(e.status))){
              this.detail=null;
              this.modal=null;
              this.error='Resursa nu mai este disponibila.';
            }else{
              console.warn('[SSE WEB] Detalii:',e.message);
            }
          }
        }

        console.log('[SSE WEB] SINCRONIZAT:',view);

      }catch(e){
        // O eroare de retea nu goleste lista existenta.
        console.warn('[SSE WEB] Actualizare:',e.message);

      }finally{
        running=false;
        if(pending)schedule();
      }
    };

    sse.onopen=()=>{
      if(!active())return;

      this.sseConnected=true;
      this.sseEpoch++;

      console.log('[SSE WEB] CONECTAT');

      // Sincronizare REST inclusiv dupa reconectare.
      pending=true;
      schedule();
    };

    sse.onerror=()=>{
      if(!active())return;

      this.sseConnected=false;
      this.sseEpoch++;
      pending=true;

      if(timer!==null){
        clearTimeout(timer);
        timer=null;
      }

      console.log('[SSE WEB] CONEXIUNE INTRERUPTA');
    };

    const onEvent=event=>{
      if(!active())return;

      const id=event.lastEventId;

      if(id){
        if(seen.has(id))return;

        seen.add(id);

        if(seen.size>512){
          seen.delete(seen.values().next().value);
        }
      }

      console.log('[SSE WEB]',event.type,'ID:',id);

      this.showToast('Ai primit o notificare noua.');

      pending=true;
      schedule();
    };

    sse.onmessage=onEvent;

    [
      'TASK_ASSIGNED',
      'TASK_UPDATED',
      'RESERVATION_CHANGED',
      'ROOM_DIRTY'
    ].forEach(name=>sse.addEventListener(name,onEvent));

    this.sseCleanup=()=>{
      stopped=true;

      if(timer!==null)clearTimeout(timer);

      seen.clear();
    };
  },

  async loadAiRooms(){
   if(!this.canWrite||this.aiLoadingRooms||this.aiBusy)return;
   this.aiLoadingRooms=true;this.aiRoomsLoaded=false;this.aiError='';
   try{const rooms=await loadAllPages('/rooms');
    this.aiRooms=rooms.filter(r=>r.operationalStatus!=='RETIRED');this.aiRoomsLoaded=true;
    if(!this.aiResult&&!this.aiRooms.some(r=>Number(r.id)===Number(this.aiForm.roomId)))this.aiForm.roomId='';
   }catch(e){this.aiRooms=[];this.aiError=e.message;}finally{this.aiLoadingRooms=false;}
  },
  resetAi(){if(this.aiBusy)return;this.aiResult=null;this.aiSuggestion=null;this.aiTaskId=null;this.aiDueAt='';this.aiError='';},
  async generateAi(){
   if(!this.canWrite||this.aiBusy||this.aiLoadingRooms||!this.aiRoomsLoaded||this.aiResult?.status==='READY'||this.aiTaskId)return;
   const roomId=safeId(this.aiForm.roomId),inputText=this.aiForm.inputText.trim();
   this.resetAi();
   if(!this.aiRooms.some(r=>Number(r.id)===roomId)){this.aiError='Alege o cameră disponibilă pentru sarcini.';return;}
   if(!inputText||inputText.length>2000){this.aiError='Introdu o descriere de 1–2000 de caractere.';return;}
   this.aiBusy=true;
   try{const d=await request('/ai/suggestions','POST',{roomId,inputText});this.aiResult=d;
    if(d?.status==='FAILED'){this.aiError='Gemini nu a putut genera o sugestie validă. Poți încerca din nou.';return;}
    if(d?.status!=='READY'||!safeId(d.id))throw Error('Backendul nu a returnat o sugestie pregătită pentru confirmare.');
    const suggestion=JSON.parse(d.suggestionJson);
    if(!suggestion||typeof suggestion.title!=='string'||typeof suggestion.description!=='string'||!ENUMS.type.includes(suggestion.type)||!ENUMS.department.includes(suggestion.department)||!ENUMS.priority.includes(suggestion.priority))throw Error('Format neașteptat al sugestiei. Nu poate fi confirmată.');
    this.aiSuggestion=suggestion;this.aiDueAt=asLocalDatetime(new Date(Date.now()+86400000).toISOString());
   }catch(e){this.aiError=e.message||'Generarea a eșuat.';}finally{this.aiBusy=false;}
  },
  async confirmAi(){
   if(!this.canWrite||this.aiBusy||this.aiResult?.status!=='READY'||!this.aiSuggestion||this.aiTaskId)return;
   this.aiError='';let dueAt;
   try{dueAt=toInstant(this.aiDueAt);if(!dueAt||Date.parse(dueAt)<=Date.now())throw Error('Alege un termen limită în viitor.');}catch(e){this.aiError=e.message;return;}
   this.aiBusy=true;
   try{const id=this.aiResult.id;const d=await request('/ai/suggestions/'+id+'/confirm','POST',{dueAt});
    if(d?.status!=='USED'||Number(d.interactionId)!==Number(id)||!safeId(d.taskId))throw Error('Răspuns de confirmare neașteptat. Verifică lista de sarcini înainte de a reîncerca.');
    this.aiResult={...this.aiResult,status:'USED'};this.aiTaskId=d.taskId;this.showToast('Sarcina #'+d.taskId+' a fost creată.');
   }catch(e){this.aiError=e.message||'Confirmarea a eșuat.';if(!e.status)this.aiError+=' Verifică lista de sarcini înainte de a reîncerca.';}finally{this.aiBusy=false;}
  },
  async loadReport(){const q=new URLSearchParams({date:this.reportDate,hotelId:String(this.hotelId)});await this.useBusy(async()=>{this.report=await request('/reports/occupancy?'+q);});},
  async loadHotel(){await this.useBusy(async()=>{let data;try{data=await request('/hotels/'+this.hotelId);}catch(e){if(e.status!==404)throw e;const all=await request('/hotels');data=all[0];}if(!data)throw Error('Nu a fost găsit hotelul.');this.hotel=data;this.hotelId=data.id;this.hotelForm={name:data.name,address:data.address,phone:data.phone,timezone:data.timezone||'Europe/Bucharest'};});},
  async saveHotel(){if(!this.isAdmin)return;const d=await this.useBusy(()=>request('/hotels/'+this.hotelId,'PUT',{...this.hotelForm}),'Datele hotelului au fost salvate.');if(d)this.hotel=d;},
  selectAccount(account){this.accountUpdate=account?{id:account.id,role:account.role,active:account.active}:{id:'',role:'STAFF',active:true};},
  async loadAccounts(){
   if(!this.isAdmin||this.busy)return;
   const revision=this.viewRevision;
   const previousId=this.accountUpdate.id;
   this.accountsLoaded=false;
   this.accounts=[];
   this.accountEmployeesLoaded=false;
   this.accountEmployeesError='';
   await this.useBusy(async()=>{
    const accounts=await request('/accounts');
    if(!Array.isArray(accounts))throw Error('Format neașteptat pentru lista conturilor.');
    if(revision!==this.viewRevision)return;
    this.accounts=accounts;
    this.accountsLoaded=true;
    this.selectAccount(accounts.find(account=>Number(account.id)===Number(previousId)));
    try{
     await this.loadLookups(['employees']);
     if(revision!==this.viewRevision)return;
     this.accountEmployeesLoaded=true;
     if(!this.eligibleAccountEmployees.some(employee=>Number(employee.id)===Number(this.accountCreate.employeeId)))this.accountCreate.employeeId='';
    }catch(e){
     if(revision===this.viewRevision)this.accountEmployeesError='Lista angajaților nu a putut fi încărcată. '+e.message;
    }
   });
  },
  async saveAccountCreate(){if(!this.isAdmin||!this.accountsLoaded||!this.accountEmployeesLoaded)return;const p={employeeId:safeId(this.accountCreate.employeeId),username:this.accountCreate.username.trim(),password:this.accountCreate.password,role:this.accountCreate.role};
   if(!this.eligibleAccountEmployees.some(e=>Number(e.id)===p.employeeId)){this.error='Alege un angajat activ fără cont.';return;}
   const d=await this.useBusy(()=>request('/accounts','POST',p),'Contul a fost creat.');if(d){this.accountCreate={employeeId:'',username:'',password:'',role:'STAFF'};await this.loadAccounts();}
  },
  async saveAccountUpdate(){if(!this.isAdmin||!this.accountsLoaded)return;const id=safeId(this.accountUpdate.id);if(!this.accounts.some(a=>Number(a.id)===id)){this.error='Selectează un cont din tabel.';return;}
   const d=await this.useBusy(()=>request('/accounts/'+id,'PUT',{role:this.accountUpdate.role,active:this.accountUpdate.active}),'Contul a fost actualizat.');if(d)await this.loadAccounts();
  }
 }
};}
global.createHotelApp=createHotelApp;
})(typeof window!=='undefined'?window:globalThis);

