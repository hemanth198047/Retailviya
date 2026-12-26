const topics: [string, string][] = [
  ['Add a product', 'Open Capture, photograph the item, enter the price and counted quantity, then save and send for review. It works without a network and uploads later.'],
  ['Publish', 'Open Products, check what was sent for review, correct it and publish. Publishing never changes stock.'],
  ['Change stock', 'Open the product and record a receipt, damage, return or count correction. The history cannot be edited.'],
  ['Supplier lists', 'Open Import, choose the supplier, preview the file and check the columns before importing. Supplier photos appear in public only once permission is recorded.'],
  ['Share', 'Open Share to make collections, QR codes and WhatsApp messages. You send each message yourself.'],
  ['Online orders', 'Open Orders. Confirming an order takes the items out of stock; cancelling a confirmed order puts them back.'],
  ['Other channels', 'Open Channels to download product files and to record marketplace orders.'],
  ['A barcode will not scan', 'Clean the label, use better light, or type the digits under the bars.'],
  ['A capture stays on the phone', 'Read the message beside it, check the network and press Retry. Do not clear the browser’s data while items are waiting.'],
  ['Forgotten password', 'There is no self-service reset yet. Contact whoever runs the system.'],
]

export function Help({ contact }: { contact: string }) {
  return (
    <>
      <h1>Help</h1>
      {topics.map(([title, text]) => <details className="panel" key={title}><summary>{title}</summary><p>{text}</p></details>)}
      <section className="panel">
        <h2>Contact support</h2>
        <p>{contact || 'No support contact has been set up. Ask the person who installed the system.'}</p>
      </section>
    </>
  )
}
