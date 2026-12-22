import messages from './messages/messages_ja.json'

function App() {
  return (
    <main>
      <h1>{messages['app.title']}</h1>
      <p>{messages['app.preparing']}</p>
    </main>
  )
}

export default App
