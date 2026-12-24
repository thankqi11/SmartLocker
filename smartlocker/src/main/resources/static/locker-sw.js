self.addEventListener('push', event => {
    const {booking, body} = event.data.json();
    if (!Number.isSafeInteger(booking)) return;
    event.waitUntil(self.registration.showNotification('SmartLocker', {
        body, tag: 'rental-' + booking, data: {booking}
    }));
});

self.addEventListener('notificationclick', event => {
    event.notification.close();
    const url = new URL('rentals/' + event.notification.data.booking, self.registration.scope);
    event.waitUntil(self.clients.openWindow(url.href));
});
