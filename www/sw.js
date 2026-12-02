importScripts('https://www.gstatic.com/firebasejs/10.12.2/firebase-app-compat.js');
importScripts('https://www.gstatic.com/firebasejs/10.12.2/firebase-messaging-compat.js');

firebase.initializeApp({
  apiKey: "AIzaSyDzHChp6u3ifr-Vk_KclEgsyQvRBoA7GTw",
  authDomain: "family-h3k.firebaseapp.com",
  projectId: "family-h3k",
  storageBucket: "family-h3k.firebasestorage.app",
  messagingSenderId: "397224469471",
  appId: "1:397224469471:web:c1e6c2d1bfaeac045c5a6a"
});

const messaging = firebase.messaging();

messaging.onBackgroundMessage((payload) => {
  const title = payload.notification?.title || "Family H3K";
  const body = payload.notification?.body || "";
  const speechText = payload.data?.speechText || `${title}. ${body}`;

  self.registration.showNotification(title, {
    body: body,
    icon: "/logo.png",
    badge: "/logo.png",
    vibrate: [500, 200, 500],
    tag: "h3k-single-alert",
    renotify: true,
    data: { url: "/?speak=" + encodeURIComponent(speechText) }
  });
});

self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const targetUrl = event.notification.data?.url || '/';
  event.waitUntil(
    clients.matchAll({ type: 'window', includeUncontrolled: true }).then((clientList) => {
      for (const client of clientList) {
        if ('focus' in client) {
          client.navigate(targetUrl);
          return client.focus();
        }
      }
      if (clients.openWindow) return clients.openWindow(targetUrl);
    })
  );
});